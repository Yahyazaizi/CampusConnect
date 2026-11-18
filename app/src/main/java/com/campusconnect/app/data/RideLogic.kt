package com.campusconnect.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Logique pure du module covoiturage (testable sans Android ni Firebase).
// Ce fichier ne sert qu'à l'AFFICHAGE et à la recherche locale : états, boutons, libellés, filtres.
// Les vraies règles (droits, transitions, places) sont appliquées par functions/rides.js et firestore.rules.
// Les limites et les messages doivent rester identiques à ceux de rides.js.

object RideStatus {
    const val OPEN = "OPEN"
    const val FULL = "FULL"
    const val CANCELLED = "CANCELLED"
    const val COMPLETED = "COMPLETED"
}

object RequestStatus {
    const val PENDING = "PENDING"
    const val ACCEPTED = "ACCEPTED"
    const val REFUSED = "REFUSED"
    const val CANCELLED = "CANCELLED"
}

/** États affichés d'un trajet : disponible, complet, annulé, terminé. */
enum class RideState(val label: String) {
    AVAILABLE("Disponible"), FULL("Complet"), CANCELLED("Annulé"), COMPLETED("Terminé")
}

/** Libellé d'une demande ou réservation. */
fun requestStatusLabel(status: String): String = when (status) {
    RequestStatus.PENDING -> "En attente"
    RequestStatus.ACCEPTED -> "Acceptée"
    RequestStatus.REFUSED -> "Refusée"
    RequestStatus.CANCELLED -> "Annulée"
    else -> status
}

/** Contribution aux frais de route : 0 = gratuit. La devise est affichée à un seul endroit. */
const val RIDE_CURRENCY = "MAD"

fun contributionLabel(contribution: Int): String = if (contribution <= 0) "Gratuit" else "$contribution $RIDE_CURRENCY"

/** Mêmes messages d'erreur que pour les événements (codes des Cloud Functions). */
fun rideActionMessage(code: String?, serverMessage: String?): String = eventActionMessage(code, serverMessage)

data class RideQuery(
    val from: String = "",
    val to: String = "",
    val date: LocalDate? = null,
    /** true : masque les trajets complets. */
    val onlyWithSeats: Boolean = true,
    /** null = pas de limite ; 0 = gratuits seulement. */
    val maxContribution: Int? = null
) {
    fun isDefault() = from.isBlank() && to.isBlank() && date == null && onlyWithSeats && maxContribution == null
}

object RideEngine {
    const val MAX_SEATS = 8
    const val MAX_REQUEST_SEATS = 4
    const val MAX_CONTRIBUTION = 1000
    const val MAX_HORIZON_MS = 180L * 24 * 3_600_000

    fun departureMillis(r: Ride): Long = r.departureAt.toDate().time

    /** Ancien trajet (modèle texte libre) : sans ville, il n'est pas affiché. */
    fun isLegacy(r: Ride): Boolean = r.fromCity.isBlank() || r.toCity.isBlank()

    fun state(r: Ride): RideState = when (r.status) {
        RideStatus.CANCELLED -> RideState.CANCELLED
        RideStatus.COMPLETED -> RideState.COMPLETED
        RideStatus.FULL -> RideState.FULL
        else -> if (r.seatsLeft <= 0) RideState.FULL else RideState.AVAILABLE
    }

    fun isActive(r: Ride): Boolean = state(r).let { it == RideState.AVAILABLE || it == RideState.FULL }

    fun hasDeparted(r: Ride, now: Long): Boolean = now >= departureMillis(r)

    fun seatsLabel(r: Ride): String = when (state(r)) {
        RideState.FULL -> "Complet"
        RideState.CANCELLED, RideState.COMPLETED -> "${r.seats} place(s) proposée(s)"
        RideState.AVAILABLE -> "${r.seatsLeft} / ${r.seats} place(s) libre(s)"
    }

    // --- Droits d'action affichés (le serveur revérifie tout) ---

    /** Raison pour laquelle une demande est impossible (null = possible). */
    fun requestBlockReason(ride: Ride, booking: RideBooking?, uid: String?, seats: Int, now: Long): String? = when {
        !uid.isNullOrEmpty() && ride.driverId == uid -> "C'est ton propre trajet."
        state(ride) == RideState.CANCELLED -> "Ce trajet a été annulé."
        state(ride) == RideState.COMPLETED -> "Ce trajet est terminé."
        state(ride) == RideState.FULL -> "Ce trajet est complet."
        hasDeparted(ride, now) -> "Le départ a déjà eu lieu."
        booking?.status == RequestStatus.PENDING -> "Ta demande est en attente."
        booking?.status == RequestStatus.ACCEPTED -> "Tu as déjà une place sur ce trajet."
        booking?.status == RequestStatus.REFUSED -> "Le conducteur a refusé ta demande."
        seats > ride.seatsLeft -> "Il ne reste que ${ride.seatsLeft} place(s)."
        else -> null
    }

    /** Annulation d'une demande ou réservation : avant le départ, tant que le trajet est actif. */
    fun canCancelBooking(booking: RideBooking?, now: Long): Boolean {
        if (booking == null) return false
        val open = booking.status == RequestStatus.PENDING || booking.status == RequestStatus.ACCEPTED
        val activeRide = booking.rideStatus == RideStatus.OPEN || booking.rideStatus == RideStatus.FULL
        val before = booking.departureAt?.toDate()?.time?.let { now < it } ?: false
        return open && activeRide && before
    }

    fun isDriver(ride: Ride, uid: String?): Boolean = !uid.isNullOrEmpty() && ride.driverId == uid

    /** Le conducteur annule avant le départ ; un administrateur (modération) peut annuler à tout moment. */
    fun canCancelRide(ride: Ride, uid: String?, isAdmin: Boolean, now: Long): Boolean =
        isActive(ride) && ((isDriver(ride, uid) && !hasDeparted(ride, now)) || isAdmin)

    /** Le conducteur termine le trajet à partir de l'heure de départ. */
    fun canComplete(ride: Ride, uid: String?, now: Long): Boolean =
        isActive(ride) && isDriver(ride, uid) && hasDeparted(ride, now)

    /** Raison pour laquelle une demande reçue ne peut pas être acceptée (null = possible). */
    fun acceptBlockReason(item: RideRequestItem, ride: Ride?, now: Long): String? = when {
        item.status != RequestStatus.PENDING -> "Cette demande a déjà été traitée."
        ride == null -> "Trajet introuvable."
        !isActive(ride) -> if (state(ride) == RideState.CANCELLED) "Ce trajet a été annulé." else "Ce trajet est terminé."
        state(ride) == RideState.FULL -> "Ce trajet est complet."
        hasDeparted(ride, now) -> "Le départ a déjà eu lieu."
        item.seats > ride.seatsLeft -> "Pas assez de places (${ride.seatsLeft} restante(s))."
        else -> null
    }

    fun canRefuse(item: RideRequestItem, ride: Ride?): Boolean =
        item.status == RequestStatus.PENDING && ride != null && isActive(ride)

    /** Coordonnées privées : conducteur, ou passager ACCEPTÉ d'un trajet non annulé. */
    fun canSeePrivateDetails(ride: Ride, booking: RideBooking?, uid: String?): Boolean =
        state(ride) != RideState.CANCELLED &&
            (isDriver(ride, uid) || (booking?.status == RequestStatus.ACCEPTED && booking.rideStatus != RideStatus.CANCELLED))

    // --- Recherche et filtres ---

    /** « Béni  Mellal » et « beni mellal » se trouvent mutuellement. */
    private fun norm(text: String) = AnnouncementEngine.normalize(text).replace(Regex("\\s+"), " ").trim()

    fun matchesCity(city: String, needle: String): Boolean {
        val n = norm(needle)
        return n.isEmpty() || norm(city).contains(n)
    }

    /**
     * Trajets réellement proposables : villes renseignées, non partis, ni annulés ni terminés ; les complets seulement
     * si [RideQuery.onlyWithSeats] est faux. Tri : départ le plus proche d'abord.
     */
    fun search(rides: List<Ride>, q: RideQuery, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Ride> =
        rides.asSequence()
            .filter { !isLegacy(it) && isActive(it) && !hasDeparted(it, now) }
            .filter { !q.onlyWithSeats || state(it) == RideState.AVAILABLE }
            .filter { matchesCity(it.fromCity, q.from) && matchesCity(it.toCity, q.to) }
            .filter { q.date == null || Instant.ofEpochMilli(departureMillis(it)).atZone(zone).toLocalDate() == q.date }
            .filter { q.maxContribution == null || it.contribution <= q.maxContribution }
            .sortedBy { departureMillis(it) }
            .toList()

    /** Mes trajets publiés : actifs d'abord (départ le plus proche), puis terminés / annulés (le plus récent d'abord). */
    fun myRides(rides: List<Ride>, uid: String?): List<Ride> {
        val mine = rides.filter { !isLegacy(it) && isDriver(it, uid) }
        val active = mine.filter { isActive(it) }.sortedBy { departureMillis(it) }
        val closed = mine.filter { !isActive(it) }.sortedByDescending { departureMillis(it) }
        return active + closed
    }

    /** Mes réservations : à venir d'abord, puis l'historique (le plus récent d'abord). */
    fun myBookings(bookings: List<RideBooking>, now: Long): List<RideBooking> {
        fun dep(b: RideBooking) = b.departureAt?.toDate()?.time ?: 0L
        val upcoming = bookings.filter { dep(it) >= now }.sortedBy { dep(it) }
        val past = bookings.filter { dep(it) < now }.sortedByDescending { dep(it) }
        return upcoming + past
    }

    /** Demandes en attente d'abord (les plus anciennes en premier), puis les traitées (les plus récentes en premier). */
    fun inbox(items: List<RideRequestItem>): List<RideRequestItem> {
        fun created(i: RideRequestItem) = i.createdAt?.toDate()?.time ?: 0L
        val pending = items.filter { it.status == RequestStatus.PENDING }.sortedBy { created(it) }
        val others = items.filter { it.status != RequestStatus.PENDING }.sortedByDescending { created(it) }
        return pending + others
    }

    fun pendingCount(items: List<RideRequestItem>): Int = items.count { it.status == RequestStatus.PENDING }
}

// --- Formulaire de publication ---

object RideFields {
    const val FROM = "fromCity"
    const val TO = "toCity"
    const val DATE = "date"
    const val TIME = "time"
    const val SEATS = "seats"
    const val CONTRIBUTION = "contribution"
    const val DESCRIPTION = "description"
    const val MEETING = "meetingPoint"
    const val CONTACT = "contact"
}

data class RideDraft(
    val fromCity: String,
    val toCity: String,
    val departureMillis: Long,
    val seats: Int,
    val contribution: Int,
    val description: String,
    val meetingPoint: String,
    val contact: String
)

data class RideFormResult(val errors: FieldErrors, val draft: RideDraft?)

object RideValidator {
    private val CITY = Regex("^\\p{L}[\\p{L} '’.-]*$")
    const val CITY_MIN = 2
    const val CITY_MAX = 60
    const val MAX_DESCRIPTION = 500
    const val MAX_MEETING = 120
    const val MAX_CONTACT = 60

    private fun city(value: String, label: String): Pair<String, String?> {
        val v = value.trim().replace(Regex("\\s+"), " ")
        val error = when {
            v.isEmpty() -> "$label obligatoire."
            v.length < CITY_MIN || v.length > CITY_MAX || !CITY.matches(v) -> "$label invalide (lettres, espaces, apostrophes et tirets)."
            else -> null
        }
        return v to error
    }

    fun validate(
        fromCity: String, toCity: String, date: String, time: String,
        seats: String, contribution: String, description: String, meetingPoint: String, contact: String,
        nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()
    ): RideFormResult {
        val errors = LinkedHashMap<String, String>()

        val (from, fromError) = city(fromCity, "La ville de départ")
        fromError?.let { errors[RideFields.FROM] = it }
        val (to, toError) = city(toCity, "La destination")
        toError?.let { errors[RideFields.TO] = it }
        if (fromError == null && toError == null &&
            AnnouncementEngine.normalize(from).trim() == AnnouncementEngine.normalize(to).trim()
        ) errors[RideFields.TO] = "Le départ et la destination doivent être différents."

        val parsed = DateTimeInput.parse(date, time, zone)
        parsed.dateError?.let { errors[RideFields.DATE] = it }
        parsed.timeError?.let { errors[RideFields.TIME] = it }
        val departure = parsed.millis ?: 0L
        if (parsed.millis != null) {
            if (departure <= nowMillis) errors[RideFields.DATE] = "Le départ doit être dans le futur."
            else if (departure > nowMillis + RideEngine.MAX_HORIZON_MS) errors[RideFields.DATE] = "Le départ ne peut pas dépasser 6 mois."
        }

        val nSeats = seats.trim().toIntOrNull()
        if (nSeats == null || nSeats < 1 || nSeats > RideEngine.MAX_SEATS) errors[RideFields.SEATS] = "Entre 1 et ${RideEngine.MAX_SEATS} places."

        // Contribution facultative : vide = 0 (gratuit)
        val c = contribution.trim()
        val nContribution = if (c.isEmpty()) 0 else c.toIntOrNull()
        if (nContribution == null || nContribution < 0 || nContribution > RideEngine.MAX_CONTRIBUTION) {
            errors[RideFields.CONTRIBUTION] = "Entre 0 et ${RideEngine.MAX_CONTRIBUTION} $RIDE_CURRENCY (laisse vide si gratuit)."
        }

        val desc = description.trim()
        if (desc.length > MAX_DESCRIPTION) errors[RideFields.DESCRIPTION] = "$MAX_DESCRIPTION caractères maximum."
        val meeting = meetingPoint.trim()
        if (meeting.length > MAX_MEETING) errors[RideFields.MEETING] = "$MAX_MEETING caractères maximum."
        val contactText = contact.trim()
        if (contactText.length > MAX_CONTACT) errors[RideFields.CONTACT] = "$MAX_CONTACT caractères maximum."

        if (errors.isNotEmpty() || nSeats == null || nContribution == null) return RideFormResult(errors, null)
        return RideFormResult(errors, RideDraft(from, to, departure, nSeats, nContribution, desc, meeting, contactText))
    }
}
