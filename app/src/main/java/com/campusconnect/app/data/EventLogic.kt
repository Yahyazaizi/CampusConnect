package com.campusconnect.app.data

import java.time.ZoneId

// Logique pure du module événements (testable sans Android ni Firebase).
// Ce fichier ne sert qu'à l'AFFICHAGE (boutons, libellés) : les vraies règles sont appliquées par les Cloud Functions
// (functions/events.js) et firestore.rules. Les constantes de temps doivent rester identiques à celles de events.js.

object RegistrationStatus {
    const val REGISTERED = "REGISTERED"
    const val CANCELLED = "CANCELLED"
}

enum class EventPhase(val label: String) {
    UPCOMING("À venir"), ONGOING("En cours"), PAST("Terminé")
}

object EventEngine {
    const val DEFAULT_DURATION_MS = 3 * 3_600_000L
    const val CHECKIN_OPENS_BEFORE_MS = 2 * 3_600_000L
    const val CHECKIN_CLOSES_AFTER_MS = 2 * 3_600_000L
    const val MAX_CAPACITY = 10_000

    fun startMillis(e: Event): Long = e.date.toDate().time

    /** Fin de l'événement ; sans `endsAt` valide (ancien événement) : début + 3 h. */
    fun endMillis(e: Event): Long {
        val start = startMillis(e)
        val end = e.endsAt?.toDate()?.time
        return if (end != null && end > start) end else start + DEFAULT_DURATION_MS
    }

    fun phase(e: Event, now: Long): EventPhase = when {
        now < startMillis(e) -> EventPhase.UPCOMING
        now <= endMillis(e) -> EventPhase.ONGOING
        else -> EventPhase.PAST
    }

    /** À venir ou en cours, du plus proche au plus lointain. */
    fun upcoming(events: List<Event>, now: Long): List<Event> =
        events.filter { phase(it, now) != EventPhase.PAST }.sortedBy { startMillis(it) }

    /** Terminés, du plus récent au plus ancien. */
    fun past(events: List<Event>, now: Long): List<Event> =
        events.filter { phase(it, now) == EventPhase.PAST }.sortedByDescending { startMillis(it) }

    fun isFull(e: Event): Boolean = e.capacity?.let { e.registeredCount >= it } ?: false

    /** Places restantes ; null = capacité illimitée. */
    fun seatsLeft(e: Event): Int? = e.capacity?.let { (it - e.registeredCount).coerceAtLeast(0) }

    fun isRegistered(reg: EventRegistration?): Boolean = reg?.status == RegistrationStatus.REGISTERED

    fun hasAttended(reg: EventRegistration?): Boolean = isRegistered(reg) && reg?.attendedAt != null

    /** Raison pour laquelle l'inscription est impossible (null = possible). */
    fun registerBlockReason(e: Event, reg: EventRegistration?, now: Long): String? = when {
        isRegistered(reg) -> "Tu es déjà inscrit."
        now >= startMillis(e) -> "Les inscriptions sont closes."
        isFull(e) -> "Cet événement est complet."
        else -> null
    }

    fun canRegister(e: Event, reg: EventRegistration?, now: Long): Boolean = registerBlockReason(e, reg, now) == null

    /** Annulation possible avant le début, tant que la présence n'est pas enregistrée. */
    fun canCancel(e: Event, reg: EventRegistration?, now: Long): Boolean =
        isRegistered(reg) && !hasAttended(reg) && now < startMillis(e)

    /** QR affichable : inscription active, pas encore pointé, événement pas fini depuis plus de 2 h. */
    fun canShowQr(e: Event, reg: EventRegistration?, now: Long): Boolean =
        isRegistered(reg) && !hasAttended(reg) && now <= endMillis(e) + CHECKIN_CLOSES_AFTER_MS

    fun checkInOpensAt(e: Event): Long = startMillis(e) - CHECKIN_OPENS_BEFORE_MS

    fun checkInClosesAt(e: Event): Long = endMillis(e) + CHECKIN_CLOSES_AFTER_MS

    fun isCheckInOpen(e: Event, now: Long): Boolean = now in checkInOpensAt(e)..checkInClosesAt(e)

    /** Affichage seulement : le serveur vérifie réellement l'organisateur (claim ADMIN + organizerId). */
    fun isOrganizer(e: Event, uid: String?): Boolean = !uid.isNullOrEmpty() && e.organizerId == uid

    /** Fin de l'événement d'après l'historique personnel (sans fin connue : début + 3 h ; sans date : null). */
    fun registrationEndMillis(reg: EventRegistration): Long? {
        val start = reg.eventDate?.toDate()?.time ?: return null
        val end = reg.eventEndsAt?.toDate()?.time
        return if (end != null && end > start) end else start + DEFAULT_DURATION_MS
    }

    /**
     * Statut affiché dans l'historique. [endMillis] = fin de l'événement (idéalement lue sur l'événement lui-même,
     * sinon sur l'historique). Une présence enregistrée prime ; « Absent » seulement une fois l'événement terminé.
     */
    fun historyLabel(reg: EventRegistration, endMillis: Long?, now: Long): String = when {
        reg.status == RegistrationStatus.CANCELLED -> "Inscription annulée"
        reg.attendedAt != null -> "Présent"
        endMillis != null && now > endMillis -> "Absent"
        else -> "Inscrit"
    }

    /** Libellé de capacité : « 12 / 30 inscrits » ou « 12 inscrits » (capacité illimitée). */
    fun capacityLabel(e: Event): String = e.capacity
        ?.let { "${e.registeredCount} / $it inscrits" }
        ?: "${e.registeredCount} inscrit(s)"
}

// --- Participants (vue organisateur) ---

enum class ParticipantFilter(val label: String) { ALL("Tous"), PRESENT("Présents"), ABSENT("Absents"), CANCELLED("Annulés") }

data class ParticipantSummary(val registered: Int, val present: Int, val cancelled: Int)

object ParticipantEngine {
    fun isActive(p: EventParticipant) = p.status == RegistrationStatus.REGISTERED
    fun isPresent(p: EventParticipant) = isActive(p) && p.attendedAt != null

    fun summary(list: List<EventParticipant>) = ParticipantSummary(
        registered = list.count { isActive(it) },
        present = list.count { isPresent(it) },
        cancelled = list.count { !isActive(it) }
    )

    /** Tri : alphabétique (sans tenir compte de la casse) ; les annulés en dernier. */
    fun filter(list: List<EventParticipant>, filter: ParticipantFilter): List<EventParticipant> {
        val kept = when (filter) {
            ParticipantFilter.ALL -> list
            ParticipantFilter.PRESENT -> list.filter { isPresent(it) }
            ParticipantFilter.ABSENT -> list.filter { isActive(it) && !isPresent(it) }
            ParticipantFilter.CANCELLED -> list.filter { !isActive(it) }
        }
        return kept.sortedWith(compareBy<EventParticipant>({ !isActive(it) }, { it.userName.lowercase() }))
    }
}

// --- Retour visuel du scanner ---

enum class ScanKind { SUCCESS, WARNING, ERROR }

data class ScanFeedback(val kind: ScanKind, val title: String, val detail: String)

object ScanFeedbacks {
    fun success(attendeeName: String) = ScanFeedback(ScanKind.SUCCESS, "Présence validée", attendeeName)

    fun notAnEventQr() = ScanFeedback(
        ScanKind.ERROR, "QR code non reconnu", "Ce n'est pas un QR code de présence CampusConnect."
    )

    /** [code] = nom du code d'erreur Firebase Functions (ALREADY_EXISTS, PERMISSION_DENIED…). */
    fun fromError(code: String?, serverMessage: String?): ScanFeedback = when (code) {
        "ALREADY_EXISTS" -> ScanFeedback(ScanKind.WARNING, "Déjà pointé", serverMessage ?: "Ce QR code a déjà été utilisé.")
        "PERMISSION_DENIED" -> ScanFeedback(ScanKind.ERROR, "Accès refusé", serverMessage ?: "Tu n'es pas l'organisateur de cet événement.")
        "NOT_FOUND" -> ScanFeedback(ScanKind.ERROR, "QR code inconnu", serverMessage ?: "Ce QR code n'existe pas.")
        "FAILED_PRECONDITION", "INVALID_ARGUMENT" ->
            ScanFeedback(ScanKind.ERROR, "QR code refusé", serverMessage ?: "Ce QR code n'est pas valable.")
        "UNAVAILABLE", "DEADLINE_EXCEEDED" ->
            ScanFeedback(ScanKind.ERROR, "Pas de connexion", "Impossible de vérifier ce QR code. Réessaie dès que le réseau revient.")
        "UNAUTHENTICATED" -> ScanFeedback(ScanKind.ERROR, "Session expirée", "Reconnecte-toi puis réessaie.")
        else -> ScanFeedback(ScanKind.ERROR, "Erreur", "Une erreur est survenue. Réessaie.")
    }
}

/** Message d'erreur en français pour inscription / annulation / affichage du QR. */
fun eventActionMessage(code: String?, serverMessage: String?): String = when (code) {
    "UNAVAILABLE", "DEADLINE_EXCEEDED" -> "Connexion impossible. Vérifie ton réseau et réessaie."
    "UNAUTHENTICATED" -> "Session expirée : reconnecte-toi."
    "NOT_FOUND", "ALREADY_EXISTS", "PERMISSION_DENIED", "RESOURCE_EXHAUSTED",
    "FAILED_PRECONDITION", "INVALID_ARGUMENT" -> serverMessage?.takeIf { it.isNotBlank() } ?: "Action refusée."
    else -> "Une erreur est survenue. Réessaie."
}

// --- Formulaire de création (administrateur) ---

object EventFields {
    const val TITLE = "title"
    const val DESCRIPTION = "description"
    const val LOCATION = "location"
    const val CAPACITY = "capacity"
    const val DATE = "date"
    const val TIME = "time"
    const val DURATION = "duration"
}

data class EventDraft(
    val title: String,
    val description: String,
    val location: String,
    val capacity: Int,
    val startMillis: Long,
    val endMillis: Long
)

data class EventFormResult(val errors: FieldErrors, val draft: EventDraft?)

object EventValidator {
    const val MAX_TITLE = 120
    const val MAX_LOCATION = 120
    const val MAX_DESCRIPTION = 2000
    const val MIN_DURATION = 15
    const val MAX_DURATION = 24 * 60

    fun validate(
        title: String,
        description: String,
        location: String,
        capacity: String,
        date: String,
        time: String,
        durationMinutes: String,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): EventFormResult {
        val errors = LinkedHashMap<String, String>()

        val t = title.trim()
        if (t.isEmpty()) errors[EventFields.TITLE] = "Le titre est obligatoire."
        else if (t.length > MAX_TITLE) errors[EventFields.TITLE] = "$MAX_TITLE caractères maximum."

        val loc = location.trim()
        if (loc.isEmpty()) errors[EventFields.LOCATION] = "Le lieu est obligatoire."
        else if (loc.length > MAX_LOCATION) errors[EventFields.LOCATION] = "$MAX_LOCATION caractères maximum."

        val desc = description.trim()
        if (desc.length > MAX_DESCRIPTION) errors[EventFields.DESCRIPTION] = "$MAX_DESCRIPTION caractères maximum."

        val cap = capacity.trim().toIntOrNull()
        if (cap == null || cap < 1 || cap > EventEngine.MAX_CAPACITY) {
            errors[EventFields.CAPACITY] = "Entre 1 et ${EventEngine.MAX_CAPACITY} places."
        }

        val dur = durationMinutes.trim().toIntOrNull()
        if (dur == null || dur < MIN_DURATION || dur > MAX_DURATION) {
            errors[EventFields.DURATION] = "Entre $MIN_DURATION et $MAX_DURATION minutes."
        }

        val parsed = DateTimeInput.parse(date, time, zone)
        parsed.dateError?.let { errors[EventFields.DATE] = it }
        parsed.timeError?.let { errors[EventFields.TIME] = it }
        val start = parsed.millis ?: 0L
        if (parsed.millis != null && start <= nowMillis) errors[EventFields.DATE] = "L'événement doit commencer dans le futur."

        if (errors.isNotEmpty() || cap == null || dur == null) return EventFormResult(errors, null)
        return EventFormResult(
            errors,
            EventDraft(t, desc, loc, cap, start, start + dur * 60_000L)
        )
    }
}
