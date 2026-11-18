package com.campusconnect.app.data

import com.google.firebase.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

// Logique pure de la messagerie (testable sans Android ni Firebase).
// Rappel sécurité : ces fonctions servent à l'AFFICHAGE. Droits, participants, expéditeur et compteurs de non lus
// sont décidés par les Cloud Functions (functions/lib/chat-core.js) et les règles Firestore.

object ChatConfig {
    /** Salon général public (existant) : épinglé en tête de la liste. Passe à false pour le masquer (messages conservés). */
    const val SHOW_GENERAL_ROOM = true
    const val GENERAL_ID = "general"
    const val PAGE_SIZE = 30
    const val TEXT_MAX = 1000
    const val SEARCH_MIN_CHARS = 2
    const val SEARCH_LIMIT = 20
}

/** Conversation actuellement affichée à l'écran : sert à ne pas notifier ce qu'on est en train de lire. */
object ActiveConversation {
    @Volatile var id: String? = null
}

/** Message affichable, que ce soit un message privé ou un message du salon général. */
data class ChatItem(
    val id: String,
    val senderId: String,
    val senderName: String?,     // renseigné seulement dans le salon général (public)
    val text: String,
    val createdAt: Timestamp
)

object ChatRoutes {
    const val LIST = "chat"
    const val DETAIL = "chat/{id}"
    const val NEW = "chat_new"
    private val PRIVATE_ID = Regex("^d_[0-9a-f]{32}$")

    fun isValidId(id: String?): Boolean = id != null && (id == ChatConfig.GENERAL_ID || PRIVATE_ID.matches(id))

    fun detail(id: String): String {
        require(isValidId(id)) { "Identifiant de conversation invalide" }
        return "chat/$id"
    }

    /** Itinéraire à ouvrir pour une notification ; null si l'identifiant reçu n'est pas une conversation valide. */
    fun fromNotification(conversationId: String?): String? =
        conversationId?.takeIf { it != ChatConfig.GENERAL_ID && isValidId(it) }?.let { detail(it) }
}

data class ConversationRow(val conversation: Conversation, val otherUid: String, val unread: Int, val sortMs: Long)

object ConversationEngine {
    fun otherUid(c: Conversation, uid: String): String? =
        if (uid.isNotBlank() && uid in c.participants) c.participants.firstOrNull { it != uid } else null

    fun unreadCount(c: Conversation, uid: String): Int = (c.unread[uid] ?: 0L).coerceIn(0L, 999L).toInt()

    /**
     * Une conversation vide n'apparaît que chez celui qui l'a ouverte : personne ne voit surgir
     * dans sa liste une conversation où rien ne lui a été écrit.
     */
    fun isVisible(c: Conversation, uid: String): Boolean =
        c.participants.size == 2 && uid in c.participants && (c.lastMessageAt != null || c.createdBy == uid)

    /** Lignes de la liste : plus récente en premier. */
    fun rows(list: List<Conversation>, uid: String): List<ConversationRow> =
        list.filter { isVisible(it, uid) }
            .mapNotNull { c ->
                val other = otherUid(c, uid) ?: return@mapNotNull null
                val ms = (c.lastMessageAt ?: c.createdAt)?.toDate()?.time ?: 0L
                ConversationRow(c, other, unreadCount(c, uid), ms)
            }
            .sortedWith(compareByDescending<ConversationRow> { it.sortMs }.thenBy { it.conversation.id })

    fun totalUnread(list: List<Conversation>, uid: String): Int = rows(list, uid).sumOf { it.unread }

    fun previewLabel(c: Conversation, uid: String): String = when {
        c.lastMessageAt == null -> "Aucun message"
        c.lastSenderId == uid -> "Vous : ${c.lastMessageText}"
        else -> c.lastMessageText
    }
}

object ChatTime {
    private val CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE)
    private val LONG = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)

    private fun day(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun clock(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String = Instant.ofEpochMilli(ms).atZone(zone).format(CLOCK)

    /** Date du dernier message dans la liste : heure aujourd'hui, « Hier », jour de la semaine, puis date. */
    fun listLabel(ms: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val days = ChronoUnit.DAYS.between(day(ms, zone), day(nowMs, zone))
        return when {
            days <= 0L -> clock(ms, zone)      // y compris une horloge en avance : jamais de date dans le futur
            days == 1L -> "Hier"
            days in 2L..6L -> day(ms, zone).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.FRANCE)
            else -> day(ms, zone).format(DATE)
        }
    }

    fun dayHeader(ms: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val days = ChronoUnit.DAYS.between(day(ms, zone), day(nowMs, zone))
        return when {
            days == 0L -> "Aujourd'hui"
            days == 1L -> "Hier"
            else -> day(ms, zone).format(LONG).replaceFirstChar { it.uppercase(Locale.FRANCE) }
        }
    }

    fun dayKey(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String = day(ms, zone).toString()
}

sealed interface ChatRow {
    val key: String
    data class Day(val label: String, val day: String) : ChatRow { override val key get() = "day_$day" }
    data class Message(val item: ChatItem) : ChatRow { override val key get() = "msg_${item.id}" }
}

object ChatRows {
    /** Messages (ordre chronologique) précédés d'un séparateur à chaque changement de jour. */
    fun build(items: List<ChatItem>, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): List<ChatRow> {
        val rows = ArrayList<ChatRow>(items.size + 4)
        var lastDay: String? = null
        for (item in items) {
            val ms = item.createdAt.toDate().time
            val key = ChatTime.dayKey(ms, zone)
            if (key != lastDay) {
                rows += ChatRow.Day(ChatTime.dayHeader(ms, nowMs, zone), key)
                lastDay = key
            }
            rows += ChatRow.Message(item)
        }
        return rows
    }
}

/**
 * Historique paginé : une fenêtre temps réel (les derniers messages) + des pages plus anciennes chargées à la demande.
 * Les messages déjà vus ne disparaissent pas quand la fenêtre temps réel glisse vers l'avant.
 */
object MessagePaging {
    private val ORDER = compareBy<ChatItem>({ it.createdAt.seconds }, { it.createdAt.nanoseconds }, { it.id })

    fun sorted(items: List<ChatItem>): List<ChatItem> = items.sortedWith(ORDER)

    fun applyLive(known: List<ChatItem>, live: List<ChatItem>): List<ChatItem> {
        if (live.isEmpty()) return sorted(known)
        val oldestLive = live.minWithOrNull(ORDER)!!
        val liveIds = live.mapTo(HashSet()) { it.id }
        // Un message plus récent que le début de la fenêtre et absent de celle-ci a été supprimé (modération du salon public)
        val kept = known.filter { it.id in liveIds || ORDER.compare(it, oldestLive) < 0 }
        return sorted((live + kept).distinctBy { it.id })
    }

    fun addOlder(known: List<ChatItem>, page: List<ChatItem>): List<ChatItem> = sorted((known + page).distinctBy { it.id })

    /** Il reste (probablement) des messages plus anciens quand la page demandée était pleine. */
    fun hasMore(received: Int, requested: Int): Boolean = received >= requested

    fun oldest(items: List<ChatItem>): ChatItem? = items.minWithOrNull(ORDER)
}

object ChatValidator {
    /** Texte prêt à envoyer (espaces de bord retirés) ; null s'il est vide. */
    fun clean(text: String): String? = text.replace("\r\n", "\n").trim().takeIf { it.isNotEmpty() }

    fun length(text: String): Int = text.trim().let { it.codePointCount(0, it.length) }

    fun tooLong(text: String): Boolean = length(text) > ChatConfig.TEXT_MAX
}

object ChatText {
    fun initials(name: String): String {
        val letters = name.trim().split(Regex("\\s+")).mapNotNull { part -> part.firstOrNull { it.isLetterOrDigit() } }
        return when {
            letters.isEmpty() -> "?"
            letters.size == 1 -> letters[0].uppercase(Locale.FRANCE)
            else -> (letters.first().toString() + letters.last()).uppercase(Locale.FRANCE)
        }
    }

    fun colorIndex(seed: String, count: Int): Int = Math.floorMod(seed.hashCode(), count.coerceAtLeast(1))
}
