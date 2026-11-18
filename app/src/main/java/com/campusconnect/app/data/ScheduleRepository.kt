package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Résultat d'un chargement : [skipped] documents illisibles (types incorrects…) ont été ignorés. */
data class Loaded<T>(val items: List<T>, val skipped: Int)

class ScheduleRepository(private val db: FirebaseFirestore = Firebase.firestore) {

    /**
     * Écoute une collection. Contrairement à l'ancien `asFlow()`, une erreur (réseau, droits) est PROPAGÉE
     * pour que l'écran puisse afficher un état d'erreur, et un document illisible n'invalide pas les autres.
     */
    private inline fun <reified T : Any> collectionFlow(name: String): Flow<Loaded<T>> = callbackFlow {
        val registration = db.collection(name).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            var skipped = 0
            val items = snapshot?.documents.orEmpty().mapNotNull { doc ->
                runCatching { doc.toObject(T::class.java) }.getOrNull().also { if (it == null) skipped++ }
            }
            trySend(Loaded(items, skipped))
        }
        awaitClose { registration.remove() }
    }

    fun courses(): Flow<Loaded<ScheduleItem>> = collectionFlow("schedule")

    fun exams(): Flow<Loaded<ExamItem>> = collectionFlow("exams")

    // --- Écriture : réservée aux administrateurs (firestore.rules refuse tout autre compte) ---

    suspend fun saveCourse(item: ScheduleItem) {
        val col = db.collection("schedule")
        if (item.id.isBlank()) col.add(item).await() else col.document(item.id).set(item).await()
    }

    suspend fun deleteCourse(id: String) {
        AdminCalls.deleteContent("schedule", id)   // fonction admin journalisée
    }

    suspend fun saveExam(item: ExamItem) {
        val col = db.collection("exams")
        if (item.id.isBlank()) col.add(item).await() else col.document(item.id).set(item).await()
    }

    suspend fun deleteExam(id: String) {
        AdminCalls.deleteContent("exams", id)   // fonction admin journalisée
    }
}
