package com.campusconnect.app.ui;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.CourseForm;
import com.campusconnect.app.data.ExamForm;
import com.campusconnect.app.data.ExamItem;
import com.campusconnect.app.data.FirebaseErrors;
import com.campusconnect.app.data.Listener;
import com.campusconnect.app.data.Loaded;
import com.campusconnect.app.data.Permission;
import com.campusconnect.app.data.Permissions;
import com.campusconnect.app.data.ProfileRepository;
import com.campusconnect.app.data.ResolvedCourses;
import com.campusconnect.app.data.ResolvedExams;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.data.ScheduleEngine;
import com.campusconnect.app.data.ScheduleFilter;
import com.campusconnect.app.data.ScheduleItem;
import com.campusconnect.app.data.ScheduleRepository;
import com.campusconnect.app.data.ScheduleValidator;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.data.UserProfile;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.ListenerRegistration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

public class ScheduleViewModel extends ViewModel {
    static final long PROFILE_TIMEOUT_MS = 5_000L;

    private final ScheduleRepository repo;
    private final ProfileRepository profiles;

    private final MutableLiveData<ScheduleState> state = new MutableLiveData<ScheduleState>(ScheduleState.Loading.INSTANCE);
    private final MutableLiveData<ScheduleTab> tab = new MutableLiveData<>(ScheduleTab.DAY);
    private final MutableLiveData<LocalDate> selectedDate = new MutableLiveData<>(LocalDate.now());
    private final MutableLiveData<ScheduleFilter> filter = new MutableLiveData<>(new ScheduleFilter());
    /** Retour des actions d'administration (succès ou raison du refus). */
    private final MutableLiveData<String> adminMessage = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);

    private boolean filterTouched = false;

    // --- Flux emploi du temps (≈ retryTick.flatMapLatest { combine(courses, exams) }) ---
    private int dataGeneration = 0;
    private ListenerRegistration coursesRegistration;
    private ListenerRegistration examsRegistration;
    private Loaded<ScheduleItem> lastCourses;
    private Loaded<ExamItem> lastExams;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private ListenerRegistration profileRegistration;
    private Runnable profileTimeout;
    private boolean profileDone = false;

    public ScheduleViewModel() {
        this(new ScheduleRepository(), new ProfileRepository());
    }

    public ScheduleViewModel(ScheduleRepository repo, ProfileRepository profiles) {
        this.repo = repo;
        this.profiles = profiles;
        startData();
        prefillFilterFromProfile();
    }

    public LiveData<ScheduleState> getState() { return state; }
    public LiveData<ScheduleTab> getTab() { return tab; }
    public void setTab(ScheduleTab value) { tab.setValue(value); }
    public LiveData<LocalDate> getSelectedDate() { return selectedDate; }
    public void setSelectedDate(LocalDate value) { selectedDate.setValue(value); }
    public LiveData<ScheduleFilter> getFilter() { return filter; }
    public LiveData<String> getAdminMessage() { return adminMessage; }
    public LiveData<Boolean> isBusy() { return busy; }

    // ------------------------------------------------------------------------------------------------------------

    private void startData() {
        final int gen = ++dataGeneration;
        removeDataRegistrations();
        lastCourses = null;
        lastExams = null;
        state.setValue(ScheduleState.Loading.INSTANCE); // onStart { emit(Loading) }
        try {
            coursesRegistration = repo.listenCourses(new Listener<Loaded<ScheduleItem>>() {
                @Override public void onValue(Loaded<ScheduleItem> value) {
                    if (gen != dataGeneration || value == null) return;
                    lastCourses = value;
                    emitIfReady();
                }
                @Override public void onError(Exception e) { fail(gen, e); }
                @Override public void onComplete() { }
            });
            examsRegistration = repo.listenExams(new Listener<Loaded<ExamItem>>() {
                @Override public void onValue(Loaded<ExamItem> value) {
                    if (gen != dataGeneration || value == null) return;
                    lastExams = value;
                    emitIfReady();
                }
                @Override public void onError(Exception e) { fail(gen, e); }
                @Override public void onComplete() { }
            });
        } catch (RuntimeException e) {
            fail(gen, e);
        }
    }

    /** combine : n'émet qu'une fois les deux sources arrivées, puis à chaque nouvelle valeur de l'une ou l'autre. */
    private void emitIfReady() {
        if (lastCourses != null && lastExams != null) state.setValue(build(lastCourses, lastExams));
    }

    /** .catch { emit(Error(...)) } : le flux est terminé, plus aucune valeur n'est prise en compte jusqu'à retry(). */
    private void fail(int gen, Exception e) {
        if (gen != dataGeneration) return;
        dataGeneration++;
        removeDataRegistrations();
        state.setValue(new ScheduleState.Error(FirebaseErrors.toFrenchMessage(e)));
    }

    private void removeDataRegistrations() {
        if (coursesRegistration != null) {
            try { coursesRegistration.remove(); } catch (RuntimeException ignored) { }
            coursesRegistration = null;
        }
        if (examsRegistration != null) {
            try { examsRegistration.remove(); } catch (RuntimeException ignored) { }
            examsRegistration = null;
        }
    }

    private static ScheduleState build(Loaded<ScheduleItem> c, Loaded<ExamItem> e) {
        ResolvedCourses courses = ScheduleEngine.resolveCourses(c.getItems());
        ResolvedExams exams = ScheduleEngine.resolveExams(e.getItems());
        return new ScheduleState.Ready(new ScheduleData(
                courses.getValid(), exams.getValid(),
                courses.getInvalid(), exams.getInvalid(),
                c.getSkipped() + e.getSkipped(), c.getItems()));
    }

    /**
     * Pré-remplit le filtre avec la filière / l'année / le groupe du profil (une seule fois, sans bloquer, 5 s maximum :
     * withTimeoutOrNull(5_000) { profile().filterNotNull().first() }).
     */
    private void prefillFilterFromProfile() {
        final ListenerRegistration[] holder = new ListenerRegistration[1];
        try {
            holder[0] = profiles.listenProfile(new Listener<UserProfile>() {
                @Override public void onValue(UserProfile p) {
                    if (profileDone || p == null) return; // filterNotNull
                    profileDone = true;
                    finishProfileWait(holder[0]);
                    if (!filterTouched) {
                        filter.setValue(new ScheduleFilter(Texts.trim(p.getFiliere()), p.getAnneeEtude(), Texts.trim(p.getGroupe())));
                    }
                }
                @Override public void onError(Exception e) { // runCatching { ... }.getOrNull()
                    if (profileDone) return;
                    profileDone = true;
                    finishProfileWait(holder[0]);
                }
                @Override public void onComplete() {
                    if (profileDone) return;
                    profileDone = true;
                    finishProfileWait(holder[0]);
                }
            });
        } catch (RuntimeException e) {
            profileDone = true;
            return;
        }
        profileRegistration = holder[0];
        if (profileDone) { // un rappel synchrone est arrivé avant l'affectation
            finishProfileWait(profileRegistration);
            return;
        }
        profileTimeout = () -> {
            profileTimeout = null;
            if (profileDone) return;
            profileDone = true;
            finishProfileWait(profileRegistration);
        };
        handler.postDelayed(profileTimeout, PROFILE_TIMEOUT_MS);
    }

    private void finishProfileWait(ListenerRegistration registration) {
        if (profileTimeout != null) {
            handler.removeCallbacks(profileTimeout);
            profileTimeout = null;
        }
        if (registration != null) {
            try { registration.remove(); } catch (RuntimeException ignored) { }
        }
        profileRegistration = null;
    }

    public void retry() {
        startData();
    }

    public void updateFilter(ScheduleFilter newFilter) {
        filterTouched = true;
        filter.setValue(newFilter);
    }

    public void clearFilter() {
        updateFilter(new ScheduleFilter());
    }

    public void shiftDate(long days) {
        selectedDate.setValue(selectedDate.getValue().plusDays(days));
    }

    public void goToday() {
        selectedDate.setValue(LocalDate.now());
    }

    public void clearAdminMessage() {
        adminMessage.setValue(null);
    }

    // --- Administration (le contrôle de rôle ici est cosmétique : firestore.rules est l'autorité) ---

    private boolean allowed(Role role) {
        boolean ok = Permissions.has(role, Permission.MANAGE_EVENTS);
        if (!ok) adminMessage.setValue("Action réservée aux administrateurs.");
        return ok;
    }

    /** Renvoie les erreurs de champs ; vide = enregistré (ou refus expliqué par adminMessage). */
    public Map<String, String> saveCourse(CourseForm form, Role role, Runnable onSaved) {
        Map<String, String> none = Collections.<String, String>emptyMap();
        if (!allowed(role)) return none;
        Map<String, String> errors = ScheduleValidator.validateCourse(form);
        if (!errors.isEmpty()) return errors;
        final ScheduleItem item = ScheduleValidator.toCourse(form);
        ScheduleState current = state.getValue();
        List<ScheduleItem> raw = current instanceof ScheduleState.Ready
                ? ((ScheduleState.Ready) current).getData().getRawCourses()
                : Collections.<ScheduleItem>emptyList();
        List<ScheduleItem> conflicts = ScheduleEngine.conflictsFor(item, raw);
        if (!conflicts.isEmpty()) {
            List<String> parts = new ArrayList<>();
            for (ScheduleItem it : conflicts.subList(0, Math.min(3, conflicts.size()))) {
                parts.add(it.getCourse() + " (" + it.getDay() + " " + it.getStart() + "–" + it.getEnd()
                        + (Texts.isNotBlank(it.getRoom()) ? ", " + it.getRoom() : "") + ")");
            }
            adminMessage.setValue("Conflit horaire avec : " + String.join("; ", parts)
                    + ". Même salle, même enseignant ou même public au même moment.");
            return none;
        }
        launchAdmin("Cours enregistré ✅", onSaved, () -> repo.saveCourseTask(item));
        return none;
    }

    public void deleteCourse(String id, Role role) {
        if (!allowed(role)) return;
        launchAdmin("Cours supprimé.", null, () -> repo.deleteCourseTask(id));
    }

    public Map<String, String> saveExam(ExamForm form, Role role, Runnable onSaved) {
        Map<String, String> none = Collections.<String, String>emptyMap();
        if (!allowed(role)) return none;
        Map<String, String> errors = ScheduleValidator.validateExam(form);
        if (!errors.isEmpty()) return errors;
        launchAdmin("Enregistré ✅", onSaved, () -> repo.saveExamTask(ScheduleValidator.toExam(form)));
        return none;
    }

    public void deleteExam(String id, Role role) {
        if (!allowed(role)) return;
        launchAdmin("Supprimé.", null, () -> repo.deleteExamTask(id));
    }

    private void launchAdmin(String success, Runnable onSuccess, Callable<Task<?>> block) {
        if (Boolean.TRUE.equals(busy.getValue())) return;
        busy.setValue(true);
        adminMessage.setValue(null);
        Task<?> task;
        try {
            task = block.call();
        } catch (Exception e) {
            adminMessage.setValue(FirebaseErrors.toFrenchMessage(e));
            busy.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    adminMessage.setValue(success);
                    if (onSuccess != null) onSuccess.run();
                } else {
                    adminMessage.setValue(FirebaseErrors.toFrenchMessage(t.getException()));
                }
            } finally {
                busy.setValue(false);
            }
        });
    }

    @Override
    protected void onCleared() {
        dataGeneration++;
        removeDataRegistrations();
        profileDone = true;
        finishProfileWait(profileRegistration);
    }
}
