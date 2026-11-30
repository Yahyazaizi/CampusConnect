package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Transforme une requête Firestore en Flow temps réel. */
inline fun <reified T : Any> Query.asFlow(): Flow<List<T>> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) {
            close(error)
            return@addSnapshotListener
        }
        trySend(snapshot?.toObjects(T::class.java) ?: emptyList())
    }
    awaitClose { registration.remove() }
}

class CampusRepository {
    private val db = Firebase.firestore
    private val uid get() = Firebase.auth.currentUser?.uid.orEmpty()
    private val userName
        get() = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: Firebase.auth.currentUser?.email?.substringBefore("@").orEmpty()

    // --- Lecture temps réel ---

    fun announcements(): Flow<List<Announcement>> =
        db.collection("announcements").orderBy("createdAt", Query.Direction.DESCENDING).asFlow()

    fun schedule(): Flow<List<ScheduleItem>> =
        db.collection("schedule").orderBy("start").asFlow()

    fun rides(): Flow<List<Ride>> =
        db.collection("rides").asFlow()

    fun messages(roomId: String): Flow<List<ChatMessage>> =
        db.collection("rooms").document(roomId).collection("messages")
            .orderBy("createdAt").limitToLast(100).asFlow()

    // --- Lecture ponctuelle ---

    suspend fun faq(): List<FaqItem> =
        db.collection("faq").get().await().toObjects(FaqItem::class.java)

    // --- Écriture ---

    suspend fun createRide(from: String, to: String, departure: String, seats: Int) {
        db.collection("rides").add(
            Ride(
                driverId = uid, driverName = userName,
                from = from.trim(), to = to.trim(), departure = departure.trim(),
                seats = seats.coerceIn(1, 8)
            )
        ).await()
    }

    suspend fun joinRide(rideId: String) {
        db.collection("rides").document(rideId)
            .update("passengers", FieldValue.arrayUnion(uid)).await()
    }

    suspend fun sendMessage(roomId: String, text: String) {
        db.collection("rooms").document(roomId).collection("messages").add(
            ChatMessage(senderId = uid, senderName = userName, text = text.trim())
        ).await()
    }

    fun currentUid() = uid
}
