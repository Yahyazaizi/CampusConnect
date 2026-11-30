package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import java.util.Date
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Une page d'annonces. [cursor] sert à demander la suivante ; [skipped] = documents illisibles ignorés. */
data class AnnouncementPage(
    val items: List<Announcement>,
    val cursor: DocumentSnapshot?,
    val hasMore: Boolean,
    val skipped: Int
)

class AnnouncementRepository(
    private val db: FirebaseFirestore = Firebase.firestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val announcements get() = db.collection("announcements")
    private val uid get() = auth.currentUser?.uid.orEmpty()
    private val authorName
        get() = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@").orEmpty()

    private fun statesCol() = db.collection("users").document(uid).collection("announcementStates")

    // --- Lecture paginée (plus récentes d'abord) ---

    suspend fun firstPage(pageSize: Int): AnnouncementPage = page(null, pageSize)

    suspend fun nextPage(cursor: DocumentSnapshot, pageSize: Int): AnnouncementPage = page(cursor, pageSize)

    private suspend fun page(cursor: DocumentSnapshot?, pageSize: Int): AnnouncementPage {
        var q: Query = announcements.orderBy("createdAt", Query.Direction.DESCENDING).limit(pageSize.toLong())
        if (cursor != null) q = q.startAfter(cursor)
        val snap = q.get().await()
        var skipped = 0
        val items = snap.documents.mapNotNull { d ->
            runCatching { d.toObject(Announcement::class.java) }.getOrNull().also { if (it == null) skipped++ }
        }
        return AnnouncementPage(items, snap.documents.lastOrNull(), snap.size() >= pageSize, skipped)
    }

    /** Annonces urgentes (requête d'égalité simple : aucun index composite). Filtrage de l'expiration côté app. */
    suspend fun urgent(): List<Announcement> =
        announcements.whereEqualTo("priority", AnnouncementPriority.URGENTE.name).limit(30).get().await()
            .documents.mapNotNull { runCatching { it.toObject(Announcement::class.java) }.getOrNull() }

    suspend fun get(id: String): Announcement? =
        runCatching { announcements.document(id).get().await().toObject(Announcement::class.java) }.getOrNull()

    // --- Lu / favoris (par utilisateur, synchronisés entre appareils) ---

    fun states(): Flow<Map<String, AnnouncementState>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyMap())
            close()
            return@callbackFlow
        }
        val reg = statesCol().addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val map = snap?.documents.orEmpty().mapNotNull { d ->
                runCatching { d.id to (d.toObject(AnnouncementState::class.java) ?: AnnouncementState()) }.getOrNull()
            }.toMap()
            trySend(map)
        }
        awaitClose { reg.remove() }
    }

    suspend fun setRead(id: String, read: Boolean) {
        statesCol().document(id).set(
            mapOf("read" to read, "readAt" to if (read) FieldValue.serverTimestamp() else null),
            SetOptions.merge()
        ).await()
    }

    suspend fun setFavorite(id: String, favorite: Boolean) {
        statesCol().document(id).set(mapOf("favorite" to favorite), SetOptions.merge()).await()
    }

    suspend fun markAllRead(ids: List<String>) {
        ids.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { id ->
                batch.set(
                    statesCol().document(id),
                    mapOf("read" to true, "readAt" to FieldValue.serverTimestamp()),
                    SetOptions.merge()
                )
            }
            batch.commit().await()
        }
    }

    // --- Écriture : administrateurs uniquement (firestore.rules vérifie le claim, l'auteur et les champs) ---

    suspend fun publish(form: AnnouncementForm, expiresAtMillis: Long?) {
        val data = mutableMapOf<String, Any>(
            "title" to form.title.trim(),
            "body" to form.body.trim(),
            "category" to form.category,
            "priority" to form.priority,
            "createdAt" to FieldValue.serverTimestamp(),   // doit égaler l'heure du serveur (règles)
            "authorId" to uid,
            "authorName" to authorName
        )
        expiresAtMillis?.let { data["expiresAt"] = Timestamp(Date(it)) }
        announcements.add(data).await()
    }

    /** Modifie une annonce. `createdAt` et `authorId` ne changent pas (sauf pose de l'auteur sur une ancienne annonce). */
    suspend fun update(existing: Announcement, form: AnnouncementForm, expiresAtMillis: Long?) {
        val data = mutableMapOf<String, Any>(
            "title" to form.title.trim(),
            "body" to form.body.trim(),
            "category" to form.category,
            "priority" to form.priority,
            "updatedAt" to FieldValue.serverTimestamp(),
            "expiresAt" to (expiresAtMillis?.let { Timestamp(Date(it)) } ?: FieldValue.delete())
        )
        if (existing.authorId.isBlank()) {   // ancienne annonce sans auteur : le premier admin qui la modifie la signe
            data["authorId"] = uid
            data["authorName"] = authorName
        }
        announcements.document(existing.id).update(data).await()
    }

    suspend fun delete(id: String) {
        AdminCalls.deleteContent("announcements", id)   // fonction admin journalisée (les règles interdisent la suppression directe)
    }
}
