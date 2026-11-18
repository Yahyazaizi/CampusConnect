package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import com.google.firebase.functions.functions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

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
    private val functions = Firebase.functions
    private val uid get() = Firebase.auth.currentUser?.uid.orEmpty()

    private val userName
        get() = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: Firebase.auth.currentUser?.email?.substringBefore("@").orEmpty()

    fun announcements(): Flow<List<Announcement>> =
        db.collection("announcements")
            .orderBy("createdAt", Query.Direction.DESCENDING).asFlow()

    fun schedule(): Flow<List<ScheduleItem>> =
        db.collection("schedule").orderBy("start").asFlow()

    fun rides(): Flow<List<Ride>> =
        db.collection("rides").asFlow()

    fun messages(roomId: String): Flow<List<ChatMessage>> =
        db.collection("rooms").document(roomId).collection("messages")
            .orderBy("createdAt").limitToLast(100).asFlow()

    suspend fun faq(): List<FaqItem> =
        db.collection("faq").get().await().toObjects(FaqItem::class.java)

    suspend fun createRide(
        fromCity: String,
        toCity: String,
        departureAtMillis: Long,
        seats: Int
    ) {
        functions.getHttpsCallable("publishRide").call(
            mapOf(
                "fromCity" to fromCity.trim(),
                "toCity" to toCity.trim(),
                "departureAtMillis" to departureAtMillis,
                "seats" to seats
            )
        ).await()
    }

    suspend fun joinRide(rideId: String) {
        functions.getHttpsCallable("requestRide").call(
            mapOf("rideId" to rideId, "seats" to 1, "message" to "")
        ).await()
    }

    suspend fun sendMessage(roomId: String, text: String) {
        db.collection("rooms").document(roomId).collection("messages").add(
            ChatMessage(
                senderId = uid,
                senderName = userName,
                text = text.trim()
            )
        ).await()
    }

    fun currentUid() = uid
}
