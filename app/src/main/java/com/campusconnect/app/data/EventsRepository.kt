package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import java.util.Date
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.tasks.await

/** Jeton de QR code émis par le serveur (le jeton n'est jamais stocké sur l'appareil au-delà de l'affichage). */
data class QrTicket(val token: String, val expiresAtMillis: Long)

data class CheckInResult(val attendeeName: String, val scannedAtMillis: Long)

/** Refus ou échec d'une Cloud Function. [code] = nom du code Firebase (ALREADY_EXISTS, PERMISSION_DENIED…). */
class EventCallException(val code: String?, message: String) : Exception(message)

/**
 * Accès aux événements.
 * - Lecture : Firestore (temps réel).
 * - Inscription, annulation, QR et pointage : UNIQUEMENT via Cloud Functions (functions/events.js) ; le client n'écrit
 *   jamais une inscription, un jeton ou une présence (voir firestore.rules).
 * - Création d'événement : écriture Firestore directe, validée par les règles (admin, organisateur = soi-même).
 */
class EventsRepository(
    private val db: FirebaseFirestore = Firebase.firestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val functions: FirebaseFunctions = Firebase.functions
) {
    private val uid get() = auth.currentUser?.uid.orEmpty()
    private val organizerName
        get() = (auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@").orEmpty()).take(80)

    fun currentUid() = uid

    // --- Lecture temps réel ---

    fun events(): Flow<List<Event>> = db.collection("events").orderBy("date").asFlow()

    /** Historique personnel (inscriptions, annulations, présences). */
    fun myRegistrations(): Flow<List<EventRegistration>> =
        if (uid.isEmpty()) emptyFlow()
        else db.collection("users").document(uid).collection("eventRegistrations").asFlow()

    /** Participants d'un événement (lecture réservée aux administrateurs par les règles). */
    fun participants(eventId: String): Flow<List<EventParticipant>> =
        db.collection("events").document(eventId).collection("registrations").orderBy("registeredAt").asFlow()

    // --- Actions serveur ---

    suspend fun register(eventId: String) {
        call("registerForEvent", "eventId" to eventId)
    }

    suspend fun cancelRegistration(eventId: String) {
        call("cancelEventRegistration", "eventId" to eventId)
    }

    /** Demande un nouveau jeton de QR code (l'ancien est révoqué par le serveur). */
    suspend fun issueQr(eventId: String): QrTicket {
        val r = call("issueEventQrToken", "eventId" to eventId)
        val token = r["token"] as? String ?: throw EventCallException(null, "Réponse invalide du serveur.")
        return QrTicket(token, (r["expiresAtMillis"] as? Number)?.toLong() ?: 0L)
    }

    /** Pointage (organisateur) : le serveur vérifie tout ; le contenu du QR n'est jamais cru sur parole. */
    suspend fun checkIn(eventId: String, token: String): CheckInResult {
        val r = call("checkInAttendee", "eventId" to eventId, "token" to token)
        return CheckInResult(
            attendeeName = r["attendeeName"] as? String ?: "Participant",
            scannedAtMillis = (r["scannedAtMillis"] as? Number)?.toLong() ?: 0L
        )
    }

    private suspend fun call(name: String, vararg args: Pair<String, Any>): Map<String, Any?> {
        try {
            val result = functions.getHttpsCallable(name).call(hashMapOf(*args)).await()
            @Suppress("UNCHECKED_CAST")
            return (result.getData() as? Map<String, Any?>) ?: emptyMap()
        } catch (e: FirebaseFunctionsException) {
            throw EventCallException(e.code.name, e.message.orEmpty())
        }
    }

    // --- Administration ---

    /** Les règles exigent : admin (claim), organizerId = soi, createdAt = heure serveur, registeredCount = 0, date future. */
    suspend fun createEvent(draft: EventDraft) {
        val data = hashMapOf<String, Any>(
            "title" to draft.title,
            "description" to draft.description,
            "location" to draft.location,
            "date" to Timestamp(Date(draft.startMillis)),
            "endsAt" to Timestamp(Date(draft.endMillis)),
            "capacity" to draft.capacity,
            "organizerId" to uid,
            "organizerName" to organizerName,
            "createdAt" to FieldValue.serverTimestamp(),
            "registeredCount" to 0
        )
        db.collection("events").add(data).await()
    }
}
