package com.campusconnect.app.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

// Tous les champs ont une valeur par défaut : Firestore exige un constructeur vide
// pour reconstruire les objets avec toObject() / toObjects().

/**
 * Profil étudiant (collection users/{uid}).
 * - `name` est l'ancien champ « nom complet » : il est conservé (= « prénom nom ») pour les anciens profils.
 * - `role` est INFORMATIF : l'autorisation réelle vient du Custom Claim `role` et des règles Firestore,
 *   jamais de ce champ ni de l'interface. Un étudiant ne peut pas le modifier (voir firestore.rules).
 * - Ne pas ajouter de propriété calculée ici : Firestore la sérialiserait comme un champ.
 */
data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val nom: String = "",
    val prenom: String = "",
    val email: String = "",
    val filiere: String = "",
    val anneeEtude: Int = 0,          // 0 = non renseignée
    val groupe: String = "",
    val photoUrl: String = "",
    val role: String = Role.ETUDIANT.name,
    val createdAt: Timestamp? = null, // null pour un ancien profil non migré
    val fcmToken: String = ""
)

/**
 * Annonce (collection announcements). Les anciennes annonces (title, body, createdAt) restent valides :
 * les nouveaux champs ont des valeurs par défaut (catégorie GENERAL, priorité NORMALE, pas d'expiration).
 * - `body` = contenu ; `createdAt` = date de publication (posée par le serveur).
 * - `authorId` est vérifié par les règles (= UID de l'admin qui publie) ; `authorName` est informatif.
 */
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = AnnouncementCategory.GENERAL.name,
    val priority: String = AnnouncementPriority.NORMALE.name,
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val authorId: String = "",
    val authorName: String = ""
)

/** État personnel d'une annonce (users/{uid}/announcementStates/{announcementId}) : lu / favori. */
data class AnnouncementState(
    val read: Boolean = false,
    val favorite: Boolean = false,
    val readAt: Timestamp? = null
)

/**
 * Un cours de l'emploi du temps (collection schedule). Les anciens documents (course, room, day, start, end, group)
 * restent valides : les nouveaux champs ont des valeurs par défaut et une valeur vide/0 signifie « tous ».
 */
data class ScheduleItem(
    @DocumentId val id: String = "",
    val course: String = "",          // matière
    val teacher: String = "",         // enseignant (facultatif)
    val room: String = "",
    val day: String = "",             // Lundi … Dimanche (abréviations et anglais acceptés à la lecture)
    val start: String = "",           // HH:mm
    val end: String = "",             // HH:mm
    val group: String = "",           // vide = tous les groupes
    val filiere: String = "",         // vide = toutes les filières
    val anneeEtude: Int = 0,          // 0 = toutes les années
    val demo: Boolean = false         // true = donnée de démonstration (jamais officielle)
)

/** Examen ou événement important (collection exams), affiché dans une section distincte. */
data class ExamItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val type: String = "EXAMEN",     // EXAMEN | EVENEMENT
    val date: String = "",           // yyyy-MM-dd (texte : pas de décalage de fuseau horaire)
    val start: String = "",          // HH:mm, vide = toute la journée
    val end: String = "",
    val room: String = "",
    val filiere: String = "",
    val anneeEtude: Int = 0,
    val group: String = "",
    val description: String = "",
    val demo: Boolean = false
)

/**
 * Événement universitaire (collection events). Informations publiques uniquement.
 * - `capacity` null = illimitée (ancien événement). `registeredCount` est écrit par le SERVEUR (Cloud Function).
 * - `organizerId` : seul cet administrateur peut pointer les présences (vérifié côté serveur).
 * - `endsAt` null = durée supposée de 3 h (ancien événement).
 * - `attendees` appartient à l'ancien modèle d'inscription : conservé en lecture, ignoré et jamais écrit.
 * - Ne pas ajouter de propriété calculée ici : Firestore la sérialiserait comme un champ.
 */
data class Event(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val date: Timestamp = Timestamp.now(),
    val endsAt: Timestamp? = null,
    val capacity: Int? = null,
    val registeredCount: Int = 0,
    val organizerId: String = "",
    val organizerName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val attendees: List<String> = emptyList()
)

/**
 * Historique personnel d'une inscription (users/{uid}/eventRegistrations/{eventId}), écrit par le serveur
 * uniquement. `id` = identifiant de l'événement. Ne contient aucun jeton de QR code.
 */
data class EventRegistration(
    @DocumentId val id: String = "",
    val eventTitle: String = "",
    val eventDate: Timestamp? = null,
    val eventEndsAt: Timestamp? = null,
    val eventLocation: String = "",
    val status: String = RegistrationStatus.REGISTERED,
    val registeredAt: Timestamp? = null,
    val cancelledAt: Timestamp? = null,
    val attendedAt: Timestamp? = null
)

/** Participant vu par l'organisateur (events/{eventId}/registrations/{uid}). Le hash du jeton QR n'est pas lu. */
data class EventParticipant(
    @DocumentId val id: String = "",
    val uid: String = "",
    val userName: String = "",
    val status: String = RegistrationStatus.REGISTERED,
    val registeredAt: Timestamp? = null,
    val cancelledAt: Timestamp? = null,
    val attendedAt: Timestamp? = null
)

/**
 * Trajet de covoiturage (collection rides) : document PUBLIC, écrit uniquement par le serveur (functions/rides.js).
 * Il ne contient que des villes (pas d'adresse ni de coordonnées GPS), la date, les places, la contribution,
 * la description et le conducteur sous la forme « Prénom I. » + filière. Le rendez-vous précis et le contact sont dans
 * rides/{id}/private/contact (voir [RidePrivateDetails]).
 * - `seatsLeft` et `status` sont tenus à jour par le serveur (transactions).
 * - Les anciens trajets (from/to/departure en texte libre, passengers) n'ont pas de `fromCity` : ils sont ignorés
 *   par l'interface et jamais supprimés.
 */
data class Ride(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val driverFiliere: String = "",
    val fromCity: String = "",
    val toCity: String = "",
    val departureAt: Timestamp = Timestamp.now(),
    val seats: Int = 1,
    val seatsLeft: Int = 0,
    val pendingCount: Int = 0,
    val contribution: Int = 0,
    val description: String = "",
    val status: String = RideStatus.OPEN,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

/** Coordonnées privées d'un trajet : lisibles par le conducteur et les passagers ACCEPTÉS seulement (règles Firestore). */
data class RidePrivateDetails(
    val meetingPoint: String = "",
    val contact: String = ""
)

/** Mes réservations (users/{uid}/rideBookings/{rideId}) : écrit par le serveur. `id` = identifiant du trajet. */
data class RideBooking(
    @DocumentId val id: String = "",
    val driverName: String = "",
    val fromCity: String = "",
    val toCity: String = "",
    val departureAt: Timestamp? = null,
    val contribution: Int = 0,
    val seats: Int = 1,
    val status: String = RequestStatus.PENDING,
    val rideStatus: String = RideStatus.OPEN,
    val requestedAt: Timestamp? = null,
    val decidedAt: Timestamp? = null
)

/**
 * Demande reçue par un conducteur (users/{uid}/rideInbox/{rideId}_{passengerId}) : écrit par le serveur.
 * Le passager n'apparaît que sous la forme « Prénom I. » + filière (pas d'email, pas de nom complet).
 */
data class RideRequestItem(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val passengerId: String = "",
    val passengerName: String = "",
    val passengerFiliere: String = "",
    val seats: Int = 1,
    val message: String = "",
    val status: String = RequestStatus.PENDING,
    val fromCity: String = "",
    val toCity: String = "",
    val departureAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val decidedAt: Timestamp? = null
)

data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val createdAt: Timestamp = Timestamp.now()
)

/** Participant tel qu'il apparaît dans une conversation (instantané écrit par le serveur : nom + photo). */
data class ChatMember(
    val name: String = "",
    val photoUrl: String = ""
)

/**
 * Conversation privée : conversations/{uid1_uid2} (uids triés). Créée uniquement par la Cloud Function
 * openConversation ; la liste [participants] ne change jamais.
 */
data class Conversation(
    @DocumentId val id: String = "",
    val type: String = "PRIVATE",
    val participants: List<String> = emptyList(),
    val members: Map<String, ChatMember> = emptyMap(),
    val unread: Map<String, Long> = emptyMap(),
    val lastMessageText: String? = null,
    val lastMessageSenderId: String? = null,
    val lastMessageAt: Timestamp? = null,
    val createdBy: String = "",
    val createdAt: Timestamp? = null
)

/** conversations/{id}/messages/{messageId}. createdAt : horodatage serveur (estimé tant que l'envoi n'est pas confirmé). */
data class PrivateMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null
)

/** Annuaire minimal : directory/{uid} (écrit par le serveur ; ni e-mail ni token). */
data class DirectoryEntry(
    @DocumentId val uid: String = "",
    val name: String = "",
    val nameLower: String = "",
    val filiere: String = "",
    val anneeEtude: Int = 0,
    val photoUrl: String = ""
)

data class FaqItem(
    @DocumentId val id: String = "",
    val question: String = "",
    val answer: String = ""
)
