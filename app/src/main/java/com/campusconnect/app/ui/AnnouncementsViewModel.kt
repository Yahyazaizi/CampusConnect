package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.Announcement
import com.campusconnect.app.data.AnnouncementEngine
import com.campusconnect.app.data.AnnouncementForm
import com.campusconnect.app.data.AnnouncementQuery
import com.campusconnect.app.data.AnnouncementRepository
import com.campusconnect.app.data.AnnouncementState
import com.campusconnect.app.data.AnnouncementValidator
import com.campusconnect.app.data.FieldErrors
import com.campusconnect.app.data.Permission
import com.campusconnect.app.data.Permissions
import com.campusconnect.app.data.Role
import com.campusconnect.app.data.toFrenchMessage
import com.google.firebase.firestore.DocumentSnapshot
import java.time.LocalDate
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class AnnouncementsViewModel(
    private val repo: AnnouncementRepository = AnnouncementRepository()
) : ViewModel() {

    var items by mutableStateOf<List<Announcement>>(emptyList())
        private set
    private var urgentRaw by mutableStateOf<List<Announcement>>(emptyList())
    var states by mutableStateOf<Map<String, AnnouncementState>>(emptyMap())
        private set

    var loading by mutableStateOf(true)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var skipped by mutableStateOf(0)
        private set

    var query by mutableStateOf(AnnouncementQuery())
        private set
    /** Admins : afficher aussi les annonces expirées. */
    var showExpired by mutableStateOf(false)

    var busy by mutableStateOf(false)
        private set
    var adminMessage by mutableStateOf<String?>(null)
        private set

    /** Annonces ouvertes par lien direct, absentes des pages déjà chargées (null = introuvable). */
    private var fetched by mutableStateOf<Map<String, Announcement?>>(emptyMap())

    private var cursor: DocumentSnapshot? = null

    init {
        refresh()
        viewModelScope.launch {
            repo.states().catch { /* lu/favoris indisponibles : la liste reste utilisable */ }
                .collect { states = it }
        }
    }

    // --- Chargement progressif ---

    fun refresh() {
        viewModelScope.launch {
            loading = items.isEmpty()
            error = null
            try {
                val page = repo.firstPage(PAGE_SIZE)
                items = AnnouncementEngine.sortNewestFirst(page.items)
                cursor = page.cursor
                hasMore = page.hasMore
                skipped = page.skipped
                urgentRaw = runCatching { repo.urgent() }.getOrDefault(urgentRaw)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.toFrenchMessage()
            } finally {
                loading = false
            }
        }
    }

    fun loadMore() {
        val c = cursor
        if (!hasMore || loadingMore || loading || c == null) return
        viewModelScope.launch {
            loadingMore = true
            try {
                val page = repo.nextPage(c, PAGE_SIZE)
                items = AnnouncementEngine.merge(items, page.items)
                cursor = page.cursor ?: c
                hasMore = page.hasMore
                skipped += page.skipped
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.toFrenchMessage()
                hasMore = false   // évite une boucle de rechargement ; « Réessayer » relance tout
            } finally {
                loadingMore = false
            }
        }
    }

    // --- Recherche et filtres (appliqués aux annonces déjà chargées) ---

    fun updateQuery(q: AnnouncementQuery) {
        query = q
    }

    fun visible(isAdmin: Boolean): List<Announcement> =
        AnnouncementEngine.visible(items, states, query, now(), includeExpired = isAdmin && showExpired)

    fun urgent(): List<Announcement> =
        AnnouncementEngine.urgent(AnnouncementEngine.merge(urgentRaw, items), now())

    val unreadCount: Int get() = AnnouncementEngine.unreadCount(items, states, now())

    fun find(id: String): Announcement? =
        items.firstOrNull { it.id == id } ?: urgentRaw.firstOrNull { it.id == id } ?: fetched[id]

    /** Pour un détail ouvert hors liste : charge l'annonce. [isMissing] reste vrai si elle n'existe pas. */
    fun ensureLoaded(id: String) {
        if (find(id) != null || fetched.containsKey(id)) return
        viewModelScope.launch { fetched = fetched + (id to repo.get(id)) }
    }

    fun isMissing(id: String): Boolean = fetched.containsKey(id) && fetched[id] == null && items.none { it.id == id }

    // --- Lu / favoris ---

    fun setRead(id: String, read: Boolean) {
        viewModelScope.launch { runCatching { repo.setRead(id, read) } }
    }

    fun toggleFavorite(id: String) {
        val now = states[id]?.favorite == true
        viewModelScope.launch { runCatching { repo.setFavorite(id, !now) } }
    }

    fun markAllRead() {
        val ids = items.filter { states[it.id]?.read != true }.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch { runCatching { repo.markAllRead(ids) } }
    }

    // --- Administration (le contrôle de rôle ici est cosmétique : firestore.rules est l'autorité) ---

    fun clearAdminMessage() {
        adminMessage = null
    }

    private fun allowed(role: Role): Boolean {
        val ok = Permissions.has(role, Permission.PUBLISH_ANNOUNCEMENT)
        if (!ok) adminMessage = "Action réservée aux administrateurs."
        return ok
    }

    /** Publie (id vide) ou modifie. Renvoie les erreurs de champs ; vide = envoyé (ou refus expliqué par [adminMessage]). */
    fun save(form: AnnouncementForm, role: Role, onSaved: () -> Unit): FieldErrors {
        if (!allowed(role)) return emptyMap()
        val errors = AnnouncementValidator.validate(form, LocalDate.now())
        if (errors.isNotEmpty()) return errors
        val expires = AnnouncementValidator.expiresAtMillis(form.expires, ZoneId.systemDefault())
        val existing = if (form.id.isBlank()) null else find(form.id)
        if (form.id.isNotBlank() && existing == null) {
            adminMessage = "Annonce introuvable : actualise la liste."
            return emptyMap()
        }
        launchAdmin(if (existing == null) "Annonce publiée ✅" else "Annonce modifiée ✅", onSaved) {
            if (existing == null) repo.publish(form, expires) else repo.update(existing, form, expires)
        }
        return emptyMap()
    }

    fun delete(id: String, role: Role, onDone: () -> Unit) {
        if (!allowed(role)) return
        launchAdmin("Annonce supprimée.", onDone) { repo.delete(id) }
    }

    private fun launchAdmin(success: String, onSuccess: () -> Unit, block: suspend () -> Unit) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            adminMessage = null
            try {
                block()
                adminMessage = success
                onSuccess()
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                adminMessage = e.toFrenchMessage()
            } finally {
                busy = false
            }
        }
    }

    private fun now() = System.currentTimeMillis()

    private companion object {
        const val PAGE_SIZE = 15
    }
}
