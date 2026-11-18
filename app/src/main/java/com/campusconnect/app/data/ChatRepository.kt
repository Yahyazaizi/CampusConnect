package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.functions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Page de messages plus anciens. */
data class MessagePage(val items: List<PrivateMessage>, val hasMore: Boolean, val skipped: Int)

/**
 * Conversations privées.
 * - Lecture temps réel par écouteurs Firestore (les règles n'autorisent que les participants).
 * - Création / ouverture : Cloud Function openConversation (liste de participants contrôlée par le serveur).
 * - Envoi : écriture Firestore {senderId = uid connecté, text, createdAt = horodatage serveur}, validée par les règles ;
 *   le serveur met ensuite à jour le résumé, les non-lus et envoie la notification.
 */
class ChatRepository(
    private val db: FirebaseFirestore = Firebase.firestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val functions: FirebaseFunctions = Firebase.functions
) {
    val uid: String get() = auth.currentUser?.uid.orEmpty()

    private fun convDoc(id: String) = db.collection("conversations").document(id)
    private fun messages(id: String) = convDoc(id).collection("messages")

    /** Mes conversations (requête array-contains : exigée par les règles ; tri fait côté app, pas d'index composite). */
    fun conversations(): Flow<Loaded<Conversation>> = callbackFlow {
        val reg = db.collection("conversations").whereArrayContains("participants", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                var skipped = 0
                val items = snap?.documents.orEmpty().mapNotNull { d ->
                    runCatching { d.toObject(Conversation::class.java) }.getOrNull().also { if (it == null) skipped++ }
                }
                trySend(Loaded(items, skipped))
            }
        awaitClose { reg.remove() }
    }

    fun conversation(id: String): Flow<Conversation?> = callbackFlow {
        val reg = convDoc(id).addSnapshotListener { snap, error ->
            if (error != null) { close(error); return@addSnapshotListener }
            trySend(snap?.takeIf { it.exists() }?.let { runCatching { it.toObject(Conversation::class.java) }.getOrNull() })
        }
        awaitClose { reg.remove() }
    }

    private fun parse(d: DocumentSnapshot): PrivateMessage? =
        runCatching { d.toObject(PrivateMessage::class.java, ServerTimestampBehavior.ESTIMATE) }.getOrNull()

    /** Les [limit] derniers messages, en temps réel. */
    fun latestMessages(id: String, limit: Int = ChatLimits.PAGE_SIZE): Flow<Loaded<PrivateMessage>> = callbackFlow {
        val reg = messages(id).orderBy("createdAt", Query.Direction.DESCENDING).limit(limit.toLong())
            .addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                var skipped = 0
                val items = snap?.documents.orEmpty().mapNotNull { d -> parse(d).also { if (it == null) skipped++ } }
                trySend(Loaded(items, skipped))
            }
        awaitClose { reg.remove() }
    }

    /** Messages antérieurs à [before] (le plus ancien déjà chargé). */
    suspend fun olderMessages(id: String, before: PrivateMessage, limit: Int = ChatLimits.PAGE_SIZE): MessagePage {
        val ts: Timestamp = before.createdAt ?: return MessagePage(emptyList(), false, 0)
        val snap = messages(id)
            .orderBy("createdAt", Query.Direction.DESCENDING).orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
            .startAfter(ts, before.id).limit(limit.toLong()).get().await()
        var skipped = 0
        val items = snap.documents.mapNotNull { d -> parse(d).also { if (it == null) skipped++ } }
        return MessagePage(items, snap.size() >= limit, skipped)
    }

    /**
     * Envoie un message. Retour immédiat (le message apparaît localement, même hors ligne) ; [onError] est appelé
     * si le serveur le refuse (règles).
     */
    fun send(conversationId: String, text: String, onError: (Throwable) -> Unit) {
        messages(conversationId).document().set(
            mapOf("senderId" to uid, "text" to text, "createdAt" to FieldValue.serverTimestamp())
        ).addOnFailureListener(onError)
    }

    /** Remet à zéro MON compteur de non-lus (seule modification autorisée par les règles). */
    suspend fun markRead(conversationId: String) {
        convDoc(conversationId).update("unread.$uid", 0L).await()
    }

    /** Crée ou ouvre la conversation avec [otherUid] ; renvoie son identifiant. */
    suspend fun openConversation(otherUid: String): String {
        val res = functions.getHttpsCallable("openConversation").call(mapOf("otherUid" to otherUid)).await()
        val id = (res.getData() as? Map<*, *>)?.get("conversationId") as? String
        return id?.takeIf { it.isNotBlank() } ?: error("Réponse inattendue du serveur")
    }

    /** Recherche d'un étudiant dans l'annuaire par préfixe de nom normalisé (sans moi). */
    suspend fun searchDirectory(prefix: String, limit: Int = 20): List<DirectoryEntry> {
        val snap = db.collection("directory").orderBy("nameLower").startAt(prefix).endAt(prefix + "")
            .limit(limit.toLong() + 1).get().await()
        return snap.documents.mapNotNull { runCatching { it.toObject(DirectoryEntry::class.java) }.getOrNull() }
            .filter { it.uid != uid }.take(limit)
    }
}
