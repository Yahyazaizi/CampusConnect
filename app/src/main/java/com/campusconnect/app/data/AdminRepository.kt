package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AdminCallException(val code: String?, message: String) : Exception(message)

data class AdminUser(val uid: String, val name: String, val email: String, val role: Role, val filiere: String)
data class UsersPage(val users: List<AdminUser>, val next: String?)
data class AuditEntry(val id: String, val atMs: Long, val actorUid: String, val action: String, val targetType: String, val targetId: String, val details: Map<String, Any?>)
data class AuditPage(val entries: List<AuditEntry>, val cursor: Timestamp?, val hasMore: Boolean)
data class RideOverview(val title: String, val status: String, val requests: List<Triple<String, String, Long?>>)
data class Attendance(val registered: Long, val attended: Long, val cancelled: Long, val rate: Double?, val partial: Boolean)

/** Appel d'une fonction admin : le serveur vérifie le rôle ; ici on ne fait que transmettre et traduire les erreurs. */
internal suspend fun callAdmin(functions: FirebaseFunctions, name: String, data: Map<String, Any?> = emptyMap()): Map<String, Any?> {
    try {
        @Suppress("UNCHECKED_CAST")
        return (functions.getHttpsCallable(name).call(data).await().getData() as? Map<String, Any?>) ?: emptyMap()
    } catch (e: FirebaseFunctionsException) {
        val msg = when (e.code) {
            FirebaseFunctionsException.Code.PERMISSION_DENIED -> "Action réservée aux administrateurs."
            FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Session expirée : reconnecte-toi."
            FirebaseFunctionsException.Code.UNAVAILABLE, FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> "Connexion impossible : vérifie ton réseau."
            else -> e.message.orEmpty().ifBlank { "Opération impossible." }
        }
        throw AdminCallException(e.code.name, msg)
    }
}

/** Suppression d'un contenu géré par un admin, via la fonction journalisée (les règles interdisent la suppression directe). */
object AdminCalls {
    suspend fun deleteContent(collection: String, id: String) {
        callAdmin(Firebase.functions, "adminDeleteContent", mapOf("collection" to collection, "id" to id))
    }
}

class AdminRepository(
    private val db: FirebaseFirestore = Firebase.firestore,
    private val functions: FirebaseFunctions = Firebase.functions
) {
    private val dayFmt get() = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
    private fun DocumentSnapshot.ms(f: String): Long = getTimestamp(f)?.toDate()?.time ?: 0L
    private fun DocumentSnapshot.s(f: String): String = getString(f).orEmpty()

    suspend fun dashboard(): Dashboard = AdminParser.dashboard(callAdmin(functions, "adminDashboard"))

    suspend fun listUsers(search: String, after: String?, pageSize: Int = 20): UsersPage {
        val r = callAdmin(functions, "adminListUsers", mapOf("search" to search, "after" to after, "pageSize" to pageSize))
        val users = (r["users"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map {
            AdminUser(it["uid"].toString(), it["name"].toString(), it["email"].toString(), Role.from(it["role"] as? String), it["filiere"].toString())
        }
        return UsersPage(users, r["next"] as? String)
    }

    suspend fun setRole(uid: String, role: Role) { callAdmin(functions, "setUserRole", mapOf("uid" to uid, "role" to role.name)) }

    suspend fun delete(collection: String, id: String) = AdminCalls.deleteContent(collection, id)

    suspend fun save(kind: String, id: String?, data: Map<String, Any?>) { callAdmin(functions, "adminSaveContent", mapOf("kind" to kind, "id" to id, "data" to data)) }

    suspend fun rideOverview(rideId: String): RideOverview {
        val r = callAdmin(functions, "adminRideOverview", mapOf("rideId" to rideId))
        val ride = r["ride"] as? Map<*, *>
        val reqs = (r["requests"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map { Triple(it["passengerName"].toString(), it["status"].toString(), (it["createdAt"] as? Number)?.toLong()) }
        return RideOverview("${ride?.get("fromCity")} → ${ride?.get("toCity")}", ride?.get("status").toString(), reqs)
    }

    suspend fun eventAttendance(eventId: String): Attendance {
        val r = callAdmin(functions, "adminEventAttendance", mapOf("eventId" to eventId))
        fun n(k: String) = (r[k] as? Number)?.toLong() ?: 0L
        return Attendance(n("registered"), n("attended"), n("cancelled"), (r["rate"] as? Number)?.toDouble(), r["partial"] as? Boolean ?: false)
    }

    /** Journal : lecture directe (règles : admins seulement), du plus récent au plus ancien, 25 par page. */
    suspend fun auditPage(cursor: Timestamp?, size: Long = 25): AuditPage {
        var q: Query = db.collection("adminAuditLogs").orderBy("at", Query.Direction.DESCENDING)
        if (cursor != null) q = q.startAfter(cursor)
        val docs = q.limit(size).get().await().documents
        val entries = docs.map {
            @Suppress("UNCHECKED_CAST")
            AuditEntry(it.id, it.ms("at"), it.s("actorUid"), it.s("action"), it.s("targetType"), it.s("targetId"), (it.get("details") as? Map<String, Any?>).orEmpty())
        }
        return AuditPage(entries, docs.lastOrNull()?.getTimestamp("at"), docs.size.toLong() == size)
    }

    /** Lignes génériques (titre / détail / badge) d'une collection suivie en direct. */
    fun rows(section: AdminSection): Flow<List<AdminRow>> = callbackFlow {
        val col = section.collection ?: run { trySend(emptyList()); close(); return@callbackFlow }
        val reg = db.collection(col).limit(500).addSnapshotListener { snap, error ->
            if (error != null) { close(error); return@addSnapshotListener }
            trySend(snap?.documents.orEmpty().map { toRow(section, it) })
        }
        awaitClose { reg.remove() }
    }

    fun contentRows(kind: String): Flow<List<AdminRow>> = callbackFlow {
        val col = when (kind) { "faq" -> "faq"; "adminService" -> "adminServices"; else -> "faqCategories" }
        val reg = db.collection(col).limit(500).addSnapshotListener { snap, error ->
            if (error != null) { close(error); return@addSnapshotListener }
            trySend(snap?.documents.orEmpty().map { d ->
                when (kind) {
                    "faq" -> AdminRow(d.id, d.s("question"), d.s("answer").take(80), d.s("topic"), d.ms("updatedAt"))
                    "adminService" -> AdminRow(d.id, d.s("name"), d.s("hours"), "", d.ms("updatedAt"))
                    else -> AdminRow(d.id, d.s("name"), "ordre ${d.getLong("order") ?: 0}", "", d.ms("updatedAt"))
                }
            })
        }
        awaitClose { reg.remove() }
    }

    private fun toRow(section: AdminSection, d: DocumentSnapshot): AdminRow = when (section) {
        AdminSection.ANNOUNCEMENTS -> AdminRow(d.id, d.s("title"), "${d.s("priority")} · ${dayFmt.format(Date(d.ms("createdAt")))}", d.s("category").ifBlank { "GENERAL" }, d.ms("createdAt"))
        AdminSection.EVENTS -> {
            val start = d.ms("date"); val upcoming = start >= System.currentTimeMillis()
            AdminRow(d.id, d.s("title"), "${dayFmt.format(Date(start))} · ${d.getLong("registeredCount") ?: 0} inscrit(s)", if (upcoming) "À venir" else "Passé", start)
        }
        AdminSection.COURSES -> AdminRow(d.id, d.s("course"), "${d.s("day")} ${d.s("start")}-${d.s("end")} · ${d.s("group")}".trim(), d.s("day"), 0L)
        AdminSection.EXAMS -> AdminRow(d.id, d.s("course"), "${d.s("date")} ${d.s("start")} · ${d.s("room")}".trim(), "", d.ms("createdAt"))
        AdminSection.RIDES -> AdminRow(d.id, "${d.s("fromCity")} → ${d.s("toCity")}", "${dayFmt.format(Date(d.ms("departureAt")))} · ${d.getLong("pendingCount") ?: 0} demande(s) en attente", d.s("status"), d.ms("departureAt"))
        else -> AdminRow(d.id, d.id, "", "", 0L)
    }
}
