package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.AdminCallException
import com.campusconnect.app.data.AdminRepository
import com.campusconnect.app.data.AdminRow
import com.campusconnect.app.data.AdminSection
import com.campusconnect.app.data.AdminUser
import com.campusconnect.app.data.Attendance
import com.campusconnect.app.data.AuditEntry
import com.campusconnect.app.data.Dashboard
import com.campusconnect.app.data.RideOverview
import com.campusconnect.app.data.Role
import com.campusconnect.app.data.toFrenchMessage
import com.google.firebase.Timestamp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Un ViewModel par utilisateur (clé = uid). Il ne décide d'aucun droit : chaque appel est revérifié par le serveur. */
class AdminViewModel(private val repo: AdminRepository = AdminRepository()) : ViewModel() {

    var message by mutableStateOf<String?>(null); private set
    var busy by mutableStateOf(false); private set
    fun consumeMessage() { message = null }

    private fun fail(e: Throwable) {
        message = if (e is AdminCallException) e.message else e.toFrenchMessage()
    }

    private fun run(success: String?, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try { block(); success?.let { message = it } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { fail(e) }
            finally { busy = false }
        }
    }

    // --- Tableau de bord ---
    var dashboard by mutableStateOf<Dashboard?>(null); private set
    var dashboardLoading by mutableStateOf(false); private set
    var dashboardError by mutableStateOf<String?>(null); private set

    fun loadDashboard() {
        dashboardLoading = true; dashboardError = null
        viewModelScope.launch {
            try { dashboard = repo.dashboard() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { dashboardError = if (e is AdminCallException) e.message else e.toFrenchMessage() }
            finally { dashboardLoading = false }
        }
    }

    // --- Listes en direct (annonces, événements, cours, examens, covoiturage, contenus) ---
    var rows by mutableStateOf<List<AdminRow>>(emptyList()); private set
    var rowsLoading by mutableStateOf(false); private set
    var rowsError by mutableStateOf<String?>(null); private set
    private var rowsJob: Job? = null

    fun observe(section: AdminSection) = start { repo.rows(section) }
    fun observeContent(kind: String) = start { repo.contentRows(kind) }

    private fun start(source: () -> kotlinx.coroutines.flow.Flow<List<AdminRow>>) {
        rowsJob?.cancel(); rows = emptyList(); rowsLoading = true; rowsError = null
        rowsJob = viewModelScope.launch {
            source().catch { rowsError = it.toFrenchMessage(); rowsLoading = false }.collect { rows = it; rowsLoading = false }
        }
    }

    fun stopObserving() { rowsJob?.cancel(); rowsJob = null; rows = emptyList() }

    fun delete(section: AdminSection, id: String) {
        val col = section.collection ?: return
        run("Supprimé. L'action est enregistrée dans le journal.") { repo.delete(col, id) }
    }

    fun deleteContent(collection: String, id: String) = run("Supprimé. L'action est enregistrée dans le journal.") { repo.delete(collection, id) }

    fun save(kind: String, id: String?, data: Map<String, Any?>, onDone: () -> Unit) =
        run(if (id == null) "Créé ✅" else "Modifié ✅") { repo.save(kind, id, data); onDone() }

    // --- Utilisateurs (pagination par curseur, recherche par préfixe d'e-mail) ---
    var users by mutableStateOf<List<AdminUser>>(emptyList()); private set
    var usersNext by mutableStateOf<String?>(null); private set
    var usersLoading by mutableStateOf(false); private set
    var usersError by mutableStateOf<String?>(null); private set
    private var usersSearch = ""

    fun searchUsers(search: String) { usersSearch = search.trim(); users = emptyList(); usersNext = null; loadMoreUsers(reset = true) }

    fun loadMoreUsers(reset: Boolean = false) {
        if (usersLoading) return
        usersLoading = true; usersError = null
        val after = if (reset) null else usersNext
        viewModelScope.launch {
            try {
                val page = repo.listUsers(usersSearch, after)
                users = if (reset) page.users else (users + page.users).distinctBy { it.uid }
                usersNext = page.next
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { usersError = if (e is AdminCallException) e.message else e.toFrenchMessage() }
            finally { usersLoading = false }
        }
    }

    fun setRole(user: AdminUser, role: Role) = run("Rôle modifié. L'utilisateur doit se reconnecter.") {
        repo.setRole(user.uid, role)
        users = users.map { if (it.uid == user.uid) it.copy(role = role) else it }
    }

    // --- Journal d'audit ---
    var audit by mutableStateOf<List<AuditEntry>>(emptyList()); private set
    var auditCursor by mutableStateOf<Timestamp?>(null); private set
    var auditMore by mutableStateOf(false); private set
    var auditLoading by mutableStateOf(false); private set
    var auditError by mutableStateOf<String?>(null); private set

    fun loadAudit(reset: Boolean) {
        if (auditLoading) return
        auditLoading = true; auditError = null
        viewModelScope.launch {
            try {
                val page = repo.auditPage(if (reset) null else auditCursor)
                audit = if (reset) page.entries else (audit + page.entries).distinctBy { it.id }
                auditCursor = page.cursor; auditMore = page.hasMore
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { auditError = e.toFrenchMessage() }
            finally { auditLoading = false }
        }
    }

    // --- Détails : demandes de covoiturage, présences ---
    var rideOverview by mutableStateOf<RideOverview?>(null); private set
    var attendance by mutableStateOf<Pair<String, Attendance>?>(null); private set
    fun clearDetails() { rideOverview = null; attendance = null }

    fun openRide(rideId: String) = run(null) { rideOverview = repo.rideOverview(rideId) }
    fun openAttendance(eventId: String, title: String) = run(null) { attendance = title to repo.eventAttendance(eventId) }
}
