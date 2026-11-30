package com.campusconnect.app.data

import java.text.Normalizer
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

// Logique pure du module annonces (testable sans Android ni Firebase).

enum class AnnouncementCategory(val label: String) {
    GENERAL("Général"),
    SCOLARITE("Scolarité"),
    EXAMENS("Examens"),
    EVENEMENTS("Événements"),
    VIE_CAMPUS("Vie du campus"),
    STAGES("Stages et emploi");

    companion object {
        /** Valeur inconnue ou vide (ancienne annonce) -> GENERAL. */
        fun from(raw: String?): AnnouncementCategory =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase(Locale.ROOT) } ?: GENERAL
    }
}

enum class AnnouncementPriority(val label: String, val rank: Int) {
    NORMALE("Normale", 0),
    IMPORTANTE("Importante", 1),
    URGENTE("Urgente", 2);

    companion object {
        fun from(raw: String?): AnnouncementPriority =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase(Locale.ROOT) } ?: NORMALE
    }
}

enum class AnnouncementMode(val label: String) { ALL("Toutes"), UNREAD("Non lues"), FAVORITES("Favoris") }

data class AnnouncementQuery(
    val text: String = "",
    val category: AnnouncementCategory? = null,
    val mode: AnnouncementMode = AnnouncementMode.ALL
) {
    fun isDefault() = text.isBlank() && category == null && mode == AnnouncementMode.ALL
}

object AnnouncementEngine {

    fun createdMillis(a: Announcement): Long = a.createdAt.toDate().time

    fun isExpired(a: Announcement, nowMillis: Long): Boolean =
        a.expiresAt?.toDate()?.time?.let { it <= nowMillis } ?: false

    /** Minuscules sans accents : « Examen » et « éxamen » se trouvent mutuellement. */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)

    fun matchesText(a: Announcement, text: String): Boolean {
        val tokens = normalize(text).split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true
        val haystack = normalize(
            listOf(a.title, a.body, a.authorName, AnnouncementCategory.from(a.category).label).joinToString(" ")
        )
        return tokens.all { it in haystack }
    }

    private val newestFirst = compareByDescending<Announcement> { createdMillis(it) }.thenBy { it.id }

    fun sortNewestFirst(items: List<Announcement>): List<Announcement> = items.sortedWith(newestFirst)

    /** Fusionne deux listes sans doublon d'id (la 2e l'emporte) et trie la plus récente en premier. */
    fun merge(existing: List<Announcement>, incoming: List<Announcement>): List<Announcement> =
        sortNewestFirst((incoming + existing).distinctBy { it.id })

    /**
     * Liste affichée : plus récentes en premier, après recherche, catégorie et mode.
     * Les annonces expirées sont masquées sauf si [includeExpired] (admins).
     */
    fun visible(
        items: List<Announcement>,
        states: Map<String, AnnouncementState>,
        query: AnnouncementQuery,
        nowMillis: Long,
        includeExpired: Boolean = false
    ): List<Announcement> = sortNewestFirst(items).filter { a ->
        (includeExpired || !isExpired(a, nowMillis)) &&
            (query.category == null || AnnouncementCategory.from(a.category) == query.category) &&
            when (query.mode) {
                AnnouncementMode.ALL -> true
                AnnouncementMode.UNREAD -> states[a.id]?.read != true
                AnnouncementMode.FAVORITES -> states[a.id]?.favorite == true
            } &&
            matchesText(a, query.text)
    }

    /** Annonces urgentes encore valides, les plus récentes d'abord. */
    fun urgent(items: List<Announcement>, nowMillis: Long): List<Announcement> =
        sortNewestFirst(items.distinctBy { it.id }).filter {
            AnnouncementPriority.from(it.priority) == AnnouncementPriority.URGENTE && !isExpired(it, nowMillis)
        }

    fun unreadCount(items: List<Announcement>, states: Map<String, AnnouncementState>, nowMillis: Long): Int =
        items.count { !isExpired(it, nowMillis) && states[it.id]?.read != true }

    fun snippet(body: String, max: Int = 140): String {
        val flat = body.trim().replace(Regex("\\s+"), " ")
        return if (flat.length <= max) flat else flat.take(max).trimEnd() + "…"
    }
}

// --- Saisie administrateur ----------------------------------------------------------------------------

object AF {
    const val TITLE = "title"
    const val BODY = "body"
    const val CATEGORY = "category"
    const val PRIORITY = "priority"
    const val EXPIRES = "expires"
}

data class AnnouncementForm(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = AnnouncementCategory.GENERAL.name,
    val priority: String = AnnouncementPriority.NORMALE.name,
    val expires: String = ""        // yyyy-MM-dd, vide = n'expire jamais
)

object AnnouncementValidator {
    const val MAX_TITLE = 120
    const val MAX_BODY = 5000

    fun validate(f: AnnouncementForm, today: LocalDate): FieldErrors = buildMap {
        val title = f.title.trim()
        val body = f.body.trim()
        if (title.isEmpty()) put(AF.TITLE, "Le titre est obligatoire.")
        else if (title.length > MAX_TITLE) put(AF.TITLE, "$MAX_TITLE caractères maximum.")
        if (body.isEmpty()) put(AF.BODY, "Le contenu est obligatoire.")
        else if (body.length > MAX_BODY) put(AF.BODY, "$MAX_BODY caractères maximum.")
        if (AnnouncementCategory.entries.none { it.name == f.category }) put(AF.CATEGORY, "Catégorie invalide.")
        if (AnnouncementPriority.entries.none { it.name == f.priority }) put(AF.PRIORITY, "Priorité invalide.")
        if (f.expires.isNotBlank()) {
            val date = runCatching { LocalDate.parse(f.expires.trim()) }.getOrNull()
            if (date == null) put(AF.EXPIRES, "Date invalide (format 2026-12-31) ou laisse vide.")
            else if (date.isBefore(today)) put(AF.EXPIRES, "La date d'expiration est déjà passée.")
        }
    }

    /** L'annonce expire à la fin du jour indiqué (minuit suivant, fuseau [zone]). Null si pas d'expiration. */
    fun expiresAtMillis(expires: String, zone: ZoneId): Long? {
        if (expires.isBlank()) return null
        val date = runCatching { LocalDate.parse(expires.trim()) }.getOrNull() ?: return null
        return date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }
}
