package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.Course
import com.campusconnect.app.data.CourseForm
import com.campusconnect.app.data.ExamEntry
import com.campusconnect.app.data.ExamForm
import com.campusconnect.app.data.ExamItem
import com.campusconnect.app.data.Loaded
import com.campusconnect.app.data.Permission
import com.campusconnect.app.data.Permissions
import com.campusconnect.app.data.ProfileRepository
import com.campusconnect.app.data.Role
import com.campusconnect.app.data.ScheduleEngine
import com.campusconnect.app.data.ScheduleFilter
import com.campusconnect.app.data.ScheduleItem
import com.campusconnect.app.data.ScheduleRepository
import com.campusconnect.app.data.ScheduleValidator
import com.campusconnect.app.data.FieldErrors
import com.campusconnect.app.data.toFrenchMessage
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class ScheduleTab(val label: String) { DAY("Jour"), WEEK("Semaine"), EXAMS("Examens") }

/** Données prêtes à afficher. [invalidCourses] / [invalidExams] : entrées ignorées car illisibles ou incohérentes. */
data class ScheduleData(
    val courses: List<Course>,
    val exams: List<ExamEntry>,
    val invalidCourses: List<ScheduleItem>,
    val invalidExams: List<ExamItem>,
    val skippedDocs: Int,
    val rawCourses: List<ScheduleItem>
)

sealed interface ScheduleState {
    data object Loading : ScheduleState
    data class Error(val message: String) : ScheduleState
    data class Ready(val data: ScheduleData) : ScheduleState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleViewModel(
    private val repo: ScheduleRepository = ScheduleRepository(),
    private val profiles: ProfileRepository = ProfileRepository()
) : ViewModel() {

    var state by mutableStateOf<ScheduleState>(ScheduleState.Loading)
        private set
    var tab by mutableStateOf(ScheduleTab.DAY)
    var selectedDate by mutableStateOf(LocalDate.now())
    var filter by mutableStateOf(ScheduleFilter())
        private set

    /** Retour des actions d'administration (succès ou raison du refus). */
    var adminMessage by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    private val retryTick = MutableStateFlow(0)
    private var filterTouched = false

    init {
        viewModelScope.launch {
            retryTick.flatMapLatest {
                combine(repo.courses(), repo.exams()) { c, e -> build(c, e) }
                    .onStart { emit(ScheduleState.Loading) }
                    .catch { emit(ScheduleState.Error(it.toFrenchMessage())) }
            }.collect { state = it }
        }
        // Pré-remplit le filtre avec la filière / l'année / le groupe du profil (une seule fois, sans bloquer)
        viewModelScope.launch {
            val p = withTimeoutOrNull(5_000) { runCatching { profiles.profile().filterNotNull().first() }.getOrNull() }
            if (p != null && !filterTouched) {
                filter = ScheduleFilter(p.filiere.trim(), p.anneeEtude, p.groupe.trim())
            }
        }
    }

    private fun build(c: Loaded<ScheduleItem>, e: Loaded<ExamItem>): ScheduleState {
        val courses = ScheduleEngine.resolveCourses(c.items)
        val exams = ScheduleEngine.resolveExams(e.items)
        return ScheduleState.Ready(
            ScheduleData(
                courses = courses.valid, exams = exams.valid,
                invalidCourses = courses.invalid, invalidExams = exams.invalid,
                skippedDocs = c.skipped + e.skipped, rawCourses = c.items
            )
        )
    }

    fun retry() {
        retryTick.value++
    }

    fun updateFilter(newFilter: ScheduleFilter) {
        filterTouched = true
        filter = newFilter
    }

    fun clearFilter() = updateFilter(ScheduleFilter())

    fun shiftDate(days: Long) {
        selectedDate = selectedDate.plusDays(days)
    }

    fun goToday() {
        selectedDate = LocalDate.now()
    }

    fun clearAdminMessage() {
        adminMessage = null
    }

    // --- Administration (le contrôle de rôle ici est cosmétique : firestore.rules est l'autorité) ---

    private fun allowed(role: Role): Boolean {
        val ok = Permissions.has(role, Permission.MANAGE_EVENTS)
        if (!ok) adminMessage = "Action réservée aux administrateurs."
        return ok
    }

    /** Renvoie les erreurs de champs ; vide = enregistré (ou refus expliqué par [adminMessage]). */
    fun saveCourse(form: CourseForm, role: Role, onSaved: () -> Unit): FieldErrors {
        if (!allowed(role)) return emptyMap()
        val errors = ScheduleValidator.validateCourse(form)
        if (errors.isNotEmpty()) return errors
        val item = ScheduleValidator.toCourse(form)
        val raw = (state as? ScheduleState.Ready)?.data?.rawCourses.orEmpty()
        val conflicts = ScheduleEngine.conflictsFor(item, raw)
        if (conflicts.isNotEmpty()) {
            adminMessage = "Conflit horaire avec : " + conflicts.take(3).joinToString("; ") {
                "${it.course} (${it.day} ${it.start}–${it.end}${if (it.room.isNotBlank()) ", ${it.room}" else ""})"
            } + ". Même salle, même enseignant ou même public au même moment."
            return emptyMap()
        }
        launchAdmin("Cours enregistré ✅", onSaved) { repo.saveCourse(item) }
        return emptyMap()
    }

    fun deleteCourse(id: String, role: Role) {
        if (!allowed(role)) return
        launchAdmin("Cours supprimé.") { repo.deleteCourse(id) }
    }

    fun saveExam(form: ExamForm, role: Role, onSaved: () -> Unit): FieldErrors {
        if (!allowed(role)) return emptyMap()
        val errors = ScheduleValidator.validateExam(form)
        if (errors.isNotEmpty()) return errors
        launchAdmin("Enregistré ✅", onSaved) { repo.saveExam(ScheduleValidator.toExam(form)) }
        return emptyMap()
    }

    fun deleteExam(id: String, role: Role) {
        if (!allowed(role)) return
        launchAdmin("Supprimé.") { repo.deleteExam(id) }
    }

    private fun launchAdmin(success: String, onSuccess: () -> Unit = {}, block: suspend () -> Unit) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            adminMessage = null
            try {
                block()
                adminMessage = success
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                adminMessage = e.toFrenchMessage()
            } finally {
                busy = false
            }
        }
    }
}
