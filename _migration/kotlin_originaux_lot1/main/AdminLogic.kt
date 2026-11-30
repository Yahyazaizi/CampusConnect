package com.campusconnect.app.data

import java.text.Normalizer
import java.util.Locale

// Logique pure de l'espace administrateur (testable sans Android ni Firebase).
// SÉCURITÉ : ce fichier ne sert qu'à l'AFFICHAGE (masquer l'espace aux étudiants, confirmer, filtrer, paginer).
// Les droits sont vérifiés par les Cloud Functions (functions/admin.js : claim `role` du jeton) et par firestore.rules.

enum class AdminSection(val title: String, val emoji: String) {
    DASHBOARD("Tableau de bord", "📊"),
    ANNOUNCEMENTS("Annonces", "📢"),
    EVENTS("Événements et présences", "🎟️"),
    COURSES("Emploi du temps : cours", "🗓️"),
    EXAMS("Emploi du temps : examens", "📝"),
    RIDES("Covoiturage (consultation)", "🚗"),
    CONTENT("Catégories et contenus administratifs", "🗂️"),
    USERS("Utilisateurs et rôles", "👥"),
    AUDIT("Journal d'audit", "🧾");

    /** Collection Firestore lue en direct ; null pour les sections alimentées par une fonction serveur. */
    val collection: String? get() = when (this) {
        ANNOUNCEMENTS -> "announcements"; EVENTS -> "events"; COURSES -> "schedule"; EXAMS -> "exams"; RIDES -> "rides"
        else -> null
    }
    /** Collection acceptée par la fonction adminDeleteContent ; null si la suppression n'est pas proposée. */
    val deletable: Boolean get() = this in setOf(ANNOUNCEMENTS, EVENTS, COURSES, EXAMS)
}

object AdminAccess {
    /** Affiche ou masque l'espace admin. Aucun droit par défaut : tout rôle inconnu est un étudiant. */
    fun canEnter(role: Role): Boolean = Permissions.has(role, Permission.ACCESS_ADMIN_SPACE)
}

data class AdminRow(val id: String, val title: String, val subtitle: String, val badge: String, val sortMs: Long)

data class PageResult<T>(val items: List<T>, val page: Int, val pageCount: Int, val total: Int)

object AdminList {
    const val PAGE_SIZE = 15

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /** Recherche (titre + détail, sans accent ni casse) et filtre par badge. */
    fun filter(rows: List<AdminRow>, query: String, badge: String?): List<AdminRow> {
        val q = normalize(query)
        return rows.filter { (badge == null || it.badge == badge) && (q.isEmpty() || normalize(it.title + " " + it.subtitle).contains(q)) }
            .sortedWith(compareByDescending<AdminRow> { it.sortMs }.thenBy { it.id })
    }

    fun badges(rows: List<AdminRow>): List<String> = rows.map { it.badge }.filter { it.isNotBlank() }.distinct().sorted()

    /** Page demandée, ramenée dans les bornes (page trop grande après une suppression, liste vide…). */
    fun page(rows: List<AdminRow>, page: Int, size: Int = PAGE_SIZE): PageResult<AdminRow> {
        val count = if (rows.isEmpty()) 1 else (rows.size + size - 1) / size
        val p = page.coerceIn(0, count - 1)
        return PageResult(rows.drop(p * size).take(size), p, count, rows.size)
    }
}

/** Statistiques du tableau de bord : une valeur absente reste ABSENTE (jamais remplacée par 0). */
data class Dashboard(
    val generatedAtMs: Long?,
    val sections: Map<String, Map<String, Long>?>,
    val partial: Set<String>,
    val unavailable: Set<String>
) {
    fun value(section: String, key: String): Long? = sections[section]?.get(key)
}

object AdminParser {
    private fun num(v: Any?): Long? = when (v) { is Long -> v; is Int -> v.toLong(); is Double -> v.toLong(); is Float -> v.toLong(); else -> null }

    fun dashboard(raw: Any?): Dashboard {
        val map = raw as? Map<*, *> ?: throw IllegalArgumentException("Réponse invalide")
        val stats = map["stats"] as? Map<*, *> ?: emptyMap<Any, Any>()
        val sections = stats.entries.associate { (k, v) ->
            k.toString() to (v as? Map<*, *>)?.let { m -> m.entries.mapNotNull { (a, b) -> num(b)?.let { a.toString() to it } }.toMap() }
        }
        fun names(key: String) = (map[key] as? List<*>)?.map { it.toString() }?.toSet() ?: emptySet()
        return Dashboard(num(map["generatedAt"]), sections, names("partial"), names("unavailable"))
    }

    fun format(v: Long?): String = v?.toString() ?: "—"
    fun percent(rate: Double?): String = rate?.let { "${Math.round(it * 100)} %" } ?: "—"
}

object RoleRules {
    /** Contrôle de confort avant l'appel ; le serveur refuse de toute façon l'auto-rétrogradation. */
    fun validate(actorUid: String, targetUid: String, newRole: Role, current: Role): String? = when {
        targetUid.isBlank() -> "Utilisateur invalide."
        newRole == current -> "Cet utilisateur a déjà ce rôle."
        actorUid == targetUid && newRole != Role.ADMIN -> "Tu ne peux pas retirer ton propre rôle administrateur."
        else -> null
    }

    fun confirmation(name: String, newRole: Role): String = when (newRole) {
        Role.ADMIN -> "Donner les droits administrateur à $name ? Il pourra gérer tous les contenus et les rôles."
        Role.ETUDIANT -> "Retirer les droits administrateur à $name ? Sa session actuelle sera fermée."
    }
}

object AuditLabels {
    fun describe(action: String): String = when (action) {
        "ROLE_CHANGED" -> "Rôle modifié"
        "CONTENT_CREATED" -> "Contenu créé"
        "CONTENT_UPDATED" -> "Contenu modifié"
        "CONTENT_DELETED" -> "Contenu supprimé"
        "RIDE_REQUESTS_VIEWED" -> "Demandes de covoiturage consultées"
        else -> "Action : $action"
    }

    fun detail(details: Map<String, Any?>): String =
        details.entries.filter { it.value is String || it.value is Number || it.value is Boolean }.joinToString(" · ") { "${it.key} : ${it.value}" }
}

object DeleteConfirm {
    fun message(section: AdminSection, title: String): String {
        val what = when (section) {
            AdminSection.ANNOUNCEMENTS -> "l'annonce"; AdminSection.EVENTS -> "l'événement"
            AdminSection.COURSES -> "le cours"; AdminSection.EXAMS -> "l'examen"; else -> "cet élément"
        }
        return "Supprimer définitivement $what « ${title.take(60)} » ? Cette action est enregistrée dans le journal et ne peut pas être annulée."
    }
}
