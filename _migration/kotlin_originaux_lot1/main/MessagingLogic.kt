package com.campusconnect.app.data

import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Logique pure de la messagerie privée (testable sans Android ni Firebase).
// Rappel : la sécurité (participants, expéditeur, compteurs) est appliquée par firestore.rules et les Cloud Functions.

object ChatLimits {
    const val TEXT_MAX = 2000
    const val PAGE_SIZE = 30
    const val SEARCH_MIN = 2
}

object MessagingLogic {

    /** Identique à normalizeName() côté serveur : minuscules, sans accents, espaces simplifiés. */
    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT).trim().replace(Regex("\\s+"), " ")

    /** Préfixe de recherche dans l'annuaire, ou null si trop court. */
    fun searchPrefix(input: String): String? = normalize(input).takeIf { it.length >= ChatLimits.SEARCH_MIN }

    /** Identifiant déterministe d'une paire (même règle que le serveur ; uid alphanumériques uniquement). */
    fun conversationId(a: String, b: String): String? {
        val ok = Regex("^[A-Za-z0-9]{1,128}$")
        if (a == b || !ok.matches(a) || !ok.matches(b)) return null
        return if (a < b) "${a}_$b" else "${b}_$a"
    }

    /** Texte prêt à envoyer (espaces extrêmes retirés), ou null s'il est vide ou trop long. */
    fun cleanText(raw: String): String? = raw.trim().takeIf { it.isNotEmpty() && it.length <= ChatLimits.TEXT_MAX }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return "?"
        return parts.take(2).joinToString("") { it.first().uppercase() }
    }

    fun colorIndex(seed: String, size: Int): Int = ((seed.hashCode() % size) + size) % size

    // --- Conversations ---

    fun otherUid(c: Conversation, me: String): String? = c.participants.firstOrNull { it != me }

    fun otherMember(c: Conversation, me: String): ChatMember =
        otherUid(c, me)?.let { c.members[it] } ?: ChatMember(name = "Étudiant")

    fun unreadFor(c: Conversation, me: String): Int = (c.unread[me] ?: 0L).coerceIn(0L, 9999L).toInt()

    fun totalUnread(list: List<Conversation>, me: String): Int = list.sumOf { unreadFor(it, me) }

    private fun sortKey(c: Conversation): Long = c.lastMessageAt?.toDate()?.time ?: c.createdAt?.toDate()?.time ?: 0L

    /**
     * Conversations à afficher : où je suis participant, et qui contiennent un message OU que j'ai moi-même ouvertes
     * (une conversation vide ouverte par quelqu'un d'autre n'apparaît pas). Plus récentes d'abord.
     */
    fun visible(list: List<Conversation>, me: String): List<Conversation> =
        list.filter { me in it.participants && (it.lastMessageAt != null || it.createdBy == me) }
            .sortedWith(compareByDescending<Conversation> { sortKey(it) }.thenBy { it.id })

    fun preview(c: Conversation, me: String): String {
        val text = c.lastMessageText?.takeIf { it.isNotBlank() } ?: return "Aucun message pour l'instant"
        return if (c.lastMessageSenderId == me) "Toi : $text" else text
    }

    // --- Messages ---

    private fun at(m: PrivateMessage): Long = m.createdAt?.toDate()?.time ?: Long.MAX_VALUE   // en attente = tout en bas

    /** Fusionne sans doublon (par id ; la version reçue remplace l'ancienne) ; ordre chronologique. */
    fun merge(existing: List<PrivateMessage>, incoming: List<PrivateMessage>): List<PrivateMessage> {
        val byId = LinkedHashMap<String, PrivateMessage>()
        existing.forEach { byId[it.id] = it }
        incoming.forEach { byId[it.id] = it }
        return byId.values.sortedWith(compareBy<PrivateMessage> { at(it) }.thenBy { it.id })
    }

    // --- Dates ---

    private val zoneDefault get() = ZoneId.systemDefault()
    private val hhmm = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    private val dayMonth = DateTimeFormatter.ofPattern("dd/MM/yy", Locale.FRANCE)
    private val dayFull = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)
    private val weekday = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE)

    private fun day(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun timeText(ms: Long, zone: ZoneId = zoneDefault): String = Instant.ofEpochMilli(ms).atZone(zone).format(hhmm)

    /** Liste : aujourd'hui -> heure, hier -> « Hier », moins d'une semaine -> jour, sinon date courte. */
    fun listTime(ms: Long, nowMs: Long, zone: ZoneId = zoneDefault): String {
        val d = day(ms, zone)
        val today = day(nowMs, zone)
        return when {
            d == today -> timeText(ms, zone)
            d == today.minusDays(1) -> "Hier"
            d.isAfter(today.minusDays(7)) && d.isBefore(today) -> Instant.ofEpochMilli(ms).atZone(zone).format(weekday)
            else -> Instant.ofEpochMilli(ms).atZone(zone).format(dayMonth)
        }
    }

    /** Séparateur de jour dans la discussion. */
    fun dayLabel(ms: Long, nowMs: Long, zone: ZoneId = zoneDefault): String {
        val d = day(ms, zone)
        val today = day(nowMs, zone)
        return when (d) {
            today -> "Aujourd'hui"
            today.minusDays(1) -> "Hier"
            else -> Instant.ofEpochMilli(ms).atZone(zone).format(dayFull).replaceFirstChar { it.uppercase() }
        }
    }

    fun sameDay(a: Long, b: Long, zone: ZoneId = zoneDefault) = day(a, zone) == day(b, zone)
}
