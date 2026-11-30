package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.Event
import com.campusconnect.app.data.EventCallException
import com.campusconnect.app.data.EventParticipant
import com.campusconnect.app.data.EventRegistration
import com.campusconnect.app.data.EventValidator
import com.campusconnect.app.data.EventsRepository
import com.campusconnect.app.data.FieldErrors
import com.campusconnect.app.data.QrPayload
import com.campusconnect.app.data.ScanFeedback
import com.campusconnect.app.data.ScanFeedbacks
import com.campusconnect.app.data.eventActionMessage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

sealed interface QrState {
    data object Idle : QrState
    data object Loading : QrState
    /** [payload] = contenu du QR (préfixe + jeton aléatoire). Il n'est ni journalisé ni conservé. */
    data class Ready(val payload: String) : QrState
    data class Failed(val message: String) : QrState
}

class EventsViewModel(private val repo: EventsRepository = EventsRepository()) : ViewModel() {

    val uid get() = repo.currentUid()

    // --- Données ---
    var events by mutableStateOf<List<Event>>(emptyList())
        private set
    var registrations by mutableStateOf<Map<String, EventRegistration>>(emptyMap())
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    // --- Actions de l'étudiant ---
    var busyEventId by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var qr by mutableStateOf<QrState>(QrState.Idle)
        private set

    // --- Participants (organisateur / admin) ---
    var participants by mutableStateOf<List<EventParticipant>>(emptyList())
        private set
    var participantsLoading by mutableStateOf(false)
        private set
    var participantsError by mutableStateOf<String?>(null)
        private set

    // --- Scanner ---
    var scanFeedback by mutableStateOf<ScanFeedback?>(null)
        private set
    /** Change à chaque retour visuel : relance minuteur et vibration même si deux messages sont identiques. */
    var scanSeq by mutableIntStateOf(0)
        private set
    var scanBusy by mutableStateOf(false)
        private set
    var scannedCount by mutableIntStateOf(0)
        private set

    // --- Création (admin) ---
    var creating by mutableStateOf(false)
        private set
    var createErrors by mutableStateOf<FieldErrors>(emptyMap())
        private set
    var createError by mutableStateOf<String?>(null)
        private set

    private var eventsJob: Job? = null
    private var registrationsJob: Job? = null
    private var participantsJob: Job? = null
    private var lastRaw: String? = null
    private var lastRawAt = 0L

    init {
        start()
    }

    /** (Re)lance l'écoute des événements et de l'historique personnel. */
    fun start() {
        eventsJob?.cancel()
        registrationsJob?.cancel()
        loading = true
        error = null
        eventsJob = viewModelScope.launch {
            repo.events()
                .catch {
                    error = "Impossible de charger les événements."
                    loading = false
                }
                .collect {
                    events = it
                    error = null
                    loading = false
                }
        }
        registrationsJob = viewModelScope.launch {
            repo.myRegistrations()
                .catch { /* l'historique est un plus : les événements restent utilisables */ }
                .collect { list -> registrations = list.associateBy { it.id } }
        }
    }

    fun clearMessage() {
        message = null
    }

    // ---------------------------------------------------------------------------------------------
    // Inscription / annulation (Cloud Functions : capacité et doublons vérifiés dans une transaction serveur)

    fun register(eventId: String) = act(eventId, "Inscription confirmée ✅") { repo.register(eventId) }

    fun cancelRegistration(eventId: String) = act(eventId, "Inscription annulée.") { repo.cancelRegistration(eventId) }

    private fun act(eventId: String, success: String, block: suspend () -> Unit) {
        if (busyEventId != null) return        // un seul appel à la fois : pas de double clic
        viewModelScope.launch {
            busyEventId = eventId
            message = null
            try {
                block()
                message = success
            } catch (e: CancellationException) {
                throw e
            } catch (e: EventCallException) {
                message = eventActionMessage(e.code, e.message)
            } catch (e: Exception) {
                message = "Une erreur est survenue. Réessaie."
            } finally {
                busyEventId = null
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // QR code de l'étudiant

    fun loadQr(eventId: String) {
        qr = QrState.Loading
        viewModelScope.launch {
            qr = try {
                QrState.Ready(QrPayload.encode(repo.issueQr(eventId).token))
            } catch (e: CancellationException) {
                throw e
            } catch (e: EventCallException) {
                QrState.Failed(eventActionMessage(e.code, e.message))
            } catch (e: Exception) {
                QrState.Failed("Impossible de générer le QR code. Réessaie.")
            }
        }
    }

    fun clearQr() {
        qr = QrState.Idle
    }

    // ---------------------------------------------------------------------------------------------
    // Participants

    fun observeParticipants(eventId: String) {
        participantsJob?.cancel()
        participants = emptyList()
        participantsLoading = true
        participantsError = null
        participantsJob = viewModelScope.launch {
            repo.participants(eventId)
                .catch {
                    participantsError = "Impossible de charger les participants (droits d'administrateur requis)."
                    participantsLoading = false
                }
                .collect {
                    participants = it
                    participantsLoading = false
                }
        }
    }

    fun stopParticipants() {
        participantsJob?.cancel()
        participantsJob = null
    }

    // ---------------------------------------------------------------------------------------------
    // Scanner (organisateur)

    fun startScanSession() {
        scannedCount = 0
        scanFeedback = null
        lastRaw = null
    }

    fun dismissScanFeedback() {
        scanFeedback = null
    }

    /**
     * Reçoit le texte d'un QR. Le contenu n'est jamais considéré comme une preuve : il est seulement vérifié
     * (format) puis envoyé au serveur, qui décide. Le jeton n'est ni affiché ni journalisé.
     */
    fun onScanned(eventId: String, raw: String) {
        if (scanBusy) return
        val now = System.currentTimeMillis()
        if (raw == lastRaw && now - lastRawAt < REPEAT_WINDOW_MS) return   // la caméra relit le même QR en boucle
        lastRaw = raw
        lastRawAt = now

        val token = QrPayload.parse(raw)
        if (token == null) {
            show(ScanFeedbacks.notAnEventQr())
            return
        }
        scanBusy = true
        viewModelScope.launch {
            try {
                val result = repo.checkIn(eventId, token)
                scannedCount++
                show(ScanFeedbacks.success(result.attendeeName))
            } catch (e: CancellationException) {
                throw e
            } catch (e: EventCallException) {
                show(ScanFeedbacks.fromError(e.code, e.message))
            } catch (e: Exception) {
                show(ScanFeedbacks.fromError(null, null))
            } finally {
                scanBusy = false
                lastRawAt = System.currentTimeMillis()
            }
        }
    }

    private fun show(feedback: ScanFeedback) {
        scanFeedback = feedback
        scanSeq++
    }

    // ---------------------------------------------------------------------------------------------
    // Création d'événement (admin ; les règles Firestore refusent tout autre compte)

    fun clearCreateState() {
        createErrors = emptyMap()
        createError = null
    }

    fun createEvent(
        title: String, description: String, location: String,
        capacity: String, date: String, time: String, durationMinutes: String,
        onCreated: () -> Unit
    ) {
        if (creating) return
        createError = null
        val result = EventValidator.validate(
            title, description, location, capacity, date, time, durationMinutes, System.currentTimeMillis()
        )
        createErrors = result.errors
        val draft = result.draft ?: return
        viewModelScope.launch {
            creating = true
            try {
                repo.createEvent(draft)
                message = "Événement créé ✅"
                onCreated()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                createError = "Création refusée. Vérifie ta connexion et tes droits d'administrateur."
            } finally {
                creating = false
            }
        }
    }

    private companion object {
        const val REPEAT_WINDOW_MS = 4_000L
    }
}
