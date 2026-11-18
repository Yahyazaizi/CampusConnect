package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Assistant IA universitaire 100% compatible Spark (sans Cloud Functions, sans Blaze, sans coût externe).
 * Utilise LocalAssistantEngine pour le matching sémantique/mots-clés des FAQ et Firestore pour l'historique personnel.
 */
class AiRepository(
    private val db: FirebaseFirestore = Firebase.firestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val uid get() = auth.currentUser?.uid.orEmpty()

    private fun chatsRef() = db.collection("users").document(uid).collection("assistantChats")

    suspend fun ask(question: String, lang: AssistantLang, chatId: String?, topic: String? = null): AssistantReply {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) {
            throw AssistantException(AssistantErrors.invalid(lang))
        }
        val actualChatId = chatId?.takeIf { it.isNotBlank() } ?: "chat_${System.currentTimeMillis()}"

        // 1. Récupération des FAQ depuis Firestore (optionnel/complémentaire)
        val faqSnap = runCatching { db.collection("faq").get().await() }.getOrNull()
        val faqItems = faqSnap?.documents.orEmpty().mapNotNull { d ->
            runCatching { d.toObject(FaqItem::class.java) }.getOrNull()
        }

        // 2. Génération de la réponse via le moteur local Spark-compatible
        val detectedTopic = topic ?: LocalAssistantEngine.detectTopic(trimmed)
        val localAns = LocalAssistantEngine.generateAnswer(trimmed, lang, detectedTopic)
        val status = if (localAns.sources.isNotEmpty()) ReplyStatus.ANSWER else ReplyStatus.NO_SOURCE
        val referral = localAns.referral ?: if (status == ReplyStatus.NO_SOURCE) Referral(AssistantParser.genericServiceName(lang)) else null

        val reply = AssistantReply(
            status = status,
            text = localAns.text,
            sources = localAns.sources,
            referral = referral,
            chatId = actualChatId,
            remaining = 999,
            lang = lang
        )

        // 3. Enregistrement de l'historique dans Firestore users/{uid}/assistantChats/{actualChatId}
        if (uid.isNotEmpty()) {
            val chatDocRef = chatsRef().document(actualChatId)
            val existingSnap = runCatching { chatDocRef.get().await() }.getOrNull()
            val rawMessages = (existingSnap?.get("messages") as? List<*>)?.filterIsInstance<Map<*, *>>()?.toMutableList() ?: mutableListOf()

            val userMsg = mapOf("role" to "user", "text" to trimmed, "at" to System.currentTimeMillis())
            val assistantMsg = mapOf(
                "role" to "assistant",
                "text" to reply.text,
                "at" to System.currentTimeMillis(),
                "status" to reply.status.name,
                "sources" to reply.sources.map { mapOf("question" to it) },
                "referral" to reply.referral?.let { mapOf("name" to it.name, "email" to it.email, "phone" to it.phone, "hours" to it.hours, "location" to it.location) }
            )
            rawMessages.add(userMsg)
            rawMessages.add(assistantMsg)

            val title = existingSnap?.getString("title")?.takeIf { it.isNotBlank() } ?: ChatLogic.titleOf(trimmed)
            val chatData = mapOf(
                "id" to actualChatId,
                "title" to title,
                "lang" to lang.code,
                "updatedAt" to Timestamp.now(),
                "messages" to rawMessages
            )
            runCatching { chatDocRef.set(chatData, SetOptions.merge()).await() }
        }

        return reply
    }

    /** Conversations de l'utilisateur, la plus récente d'abord. */
    fun chats(): Flow<List<ChatSummary>> = callbackFlow {
        if (uid.isEmpty()) {
            trySend(emptyList())
            awaitClose { }
        } else {
            val registration = chatsRef().orderBy("updatedAt", Query.Direction.DESCENDING).limit(30)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents.orEmpty().map { d ->
                        ChatSummary(
                            id = d.id,
                            title = d.getString("title").orEmpty().ifBlank { "…" },
                            updatedAtMillis = d.getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
                            lang = AssistantLang.fromCode(d.getString("lang"))
                        )
                    }
                    trySend(ChatLogic.recent(list))
                }
            awaitClose { registration.remove() }
        }
    }

    suspend fun loadChat(chatId: String): List<AssistantMessage> {
        val snapshot = chatsRef().document(chatId).get().await()
        return AssistantParser.parseMessages(snapshot.get("messages"))
    }

    fun deleteChat(chatId: String) {
        if (uid.isNotEmpty()) {
            chatsRef().document(chatId).delete()
        }
    }
}
