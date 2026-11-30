package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.AdminCallException;
import com.campusconnect.app.data.AdminRepository;
import com.campusconnect.app.data.AdminRow;
import com.campusconnect.app.data.AdminSection;
import com.campusconnect.app.data.AdminUser;
import com.campusconnect.app.data.Attendance;
import com.campusconnect.app.data.AuditEntry;
import com.campusconnect.app.data.AuditPage;
import com.campusconnect.app.data.Dashboard;
import com.campusconnect.app.data.FirebaseErrors;
import com.campusconnect.app.data.Listener;
import com.campusconnect.app.data.RideOverview;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.data.TaskUtils;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.data.Tuple2;
import com.campusconnect.app.data.UsersPage;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;

/** Un ViewModel par utilisateur (clé = uid). Il ne décide d'aucun droit : chaque appel est revérifié par le serveur. */
public class AdminViewModel extends ViewModel {
    private static final String DELETED = "Supprimé. L'action est enregistrée dans le journal.";

    private final AdminRepository repo;

    private final MutableLiveData<String> message = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);

    private final MutableLiveData<Dashboard> dashboard = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> dashboardLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> dashboardError = new MutableLiveData<>(null);

    private final MutableLiveData<List<AdminRow>> rows = new MutableLiveData<>(Collections.<AdminRow>emptyList());
    private final MutableLiveData<Boolean> rowsLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> rowsError = new MutableLiveData<>(null);
    private ListenerRegistration rowsRegistration;
    private int rowsGeneration = 0;

    private final MutableLiveData<List<AdminUser>> users = new MutableLiveData<>(Collections.<AdminUser>emptyList());
    private final MutableLiveData<String> usersNext = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> usersLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> usersError = new MutableLiveData<>(null);
    private String usersSearch = "";

    private final MutableLiveData<List<AuditEntry>> audit = new MutableLiveData<>(Collections.<AuditEntry>emptyList());
    private final MutableLiveData<Timestamp> auditCursor = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> auditMore = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> auditLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> auditError = new MutableLiveData<>(null);

    private final MutableLiveData<RideOverview> rideOverview = new MutableLiveData<>(null);
    private final MutableLiveData<Tuple2<String, Attendance>> attendance = new MutableLiveData<>(null);

    public AdminViewModel() {
        this(new AdminRepository());
    }

    public AdminViewModel(AdminRepository repo) {
        this.repo = repo;
    }

    public LiveData<String> getMessage() { return message; }
    public LiveData<Boolean> isBusy() { return busy; }
    public void consumeMessage() { message.setValue(null); }

    public LiveData<Dashboard> getDashboard() { return dashboard; }
    public LiveData<Boolean> isDashboardLoading() { return dashboardLoading; }
    public LiveData<String> getDashboardError() { return dashboardError; }
    public LiveData<List<AdminRow>> getRows() { return rows; }
    public LiveData<Boolean> isRowsLoading() { return rowsLoading; }
    public LiveData<String> getRowsError() { return rowsError; }
    public LiveData<List<AdminUser>> getUsers() { return users; }
    public LiveData<String> getUsersNext() { return usersNext; }
    public LiveData<Boolean> isUsersLoading() { return usersLoading; }
    public LiveData<String> getUsersError() { return usersError; }
    public LiveData<List<AuditEntry>> getAudit() { return audit; }
    public LiveData<Timestamp> getAuditCursor() { return auditCursor; }
    public LiveData<Boolean> getAuditMore() { return auditMore; }
    public LiveData<Boolean> isAuditLoading() { return auditLoading; }
    public LiveData<String> getAuditError() { return auditError; }
    public LiveData<RideOverview> getRideOverview() { return rideOverview; }
    public LiveData<Tuple2<String, Attendance>> getAttendance() { return attendance; }

    private static boolean on(LiveData<Boolean> d) { return Boolean.TRUE.equals(d.getValue()); }

    /** Message d'erreur : le texte métier de {@link AdminCallException}, sinon la traduction française Firebase. */
    private static String messageOf(Throwable e) {
        if (e instanceof AdminCallException) return e.getMessage();
        return FirebaseErrors.toFrenchMessage(e);
    }

    private void fail(Throwable e) {
        message.setValue(messageOf(e));
    }

    private void run(String success, Callable<Task<?>> block) {
        if (on(busy)) return;
        busy.setValue(true);
        Task<?> task;
        try {
            task = block.call();
        } catch (Exception e) {
            fail(e);
            busy.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    if (success != null) message.setValue(success);
                } else {
                    fail(t.getException());
                }
            } finally {
                busy.setValue(false);
            }
        });
    }

    // --- Tableau de bord ---

    public void loadDashboard() {
        dashboardLoading.setValue(true);
        dashboardError.setValue(null);
        Task<Dashboard> task;
        try {
            task = repo.dashboardTask();
        } catch (RuntimeException e) {
            dashboardError.setValue(messageOf(e));
            dashboardLoading.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) dashboard.setValue(t.getResult());
                else dashboardError.setValue(messageOf(t.getException()));
            } finally {
                dashboardLoading.setValue(false);
            }
        });
    }

    // --- Listes en direct (annonces, événements, cours, examens, covoiturage, contenus) ---

    public void observe(AdminSection section) {
        start(l -> repo.listenRows(section, l));
    }

    public void observeContent(String kind) {
        start(l -> repo.listenContentRows(kind, l));
    }

    private interface RowsSource {
        ListenerRegistration register(Listener<List<AdminRow>> listener);
    }

    private void start(RowsSource source) {
        final int gen = ++rowsGeneration;
        removeRowsRegistration();
        rows.setValue(Collections.<AdminRow>emptyList());
        rowsLoading.setValue(true);
        rowsError.setValue(null);
        rowsRegistration = source.register(new Listener<List<AdminRow>>() {
            @Override public void onValue(List<AdminRow> value) {
                if (gen != rowsGeneration) return;
                rows.setValue(value == null ? Collections.<AdminRow>emptyList() : value);
                rowsLoading.setValue(false);
            }
            @Override public void onError(Exception e) {
                if (gen != rowsGeneration) return;
                rowsError.setValue(FirebaseErrors.toFrenchMessage(e));
                rowsLoading.setValue(false);
            }
            @Override public void onComplete() { }
        });
    }

    private void removeRowsRegistration() {
        if (rowsRegistration != null) {
            try { rowsRegistration.remove(); } catch (RuntimeException ignored) { }
            rowsRegistration = null;
        }
    }

    public void stopObserving() {
        rowsGeneration++;
        removeRowsRegistration();
        rows.setValue(Collections.<AdminRow>emptyList());
    }

    public void delete(AdminSection section, String id) {
        final String col = section.getCollection();
        if (col == null) return;
        run(DELETED, () -> repo.deleteTask(col, id));
    }

    public void deleteContent(String collection, String id) {
        run(DELETED, () -> repo.deleteTask(collection, id));
    }

    public void save(String kind, String id, Map<String, Object> data, Runnable onDone) {
        run(id == null ? "Créé ✅" : "Modifié ✅", () -> TaskUtils.map(repo.saveTask(kind, id, data), r -> {
            if (onDone != null) onDone.run();
            return (Void) null;
        }));
    }

    // --- Utilisateurs (pagination par curseur, recherche par préfixe d'e-mail) ---

    public void searchUsers(String search) {
        usersSearch = Texts.trim(search);
        users.setValue(Collections.<AdminUser>emptyList());
        usersNext.setValue(null);
        loadMoreUsers(true);
    }

    public void loadMoreUsers() {
        loadMoreUsers(false);
    }

    public void loadMoreUsers(final boolean reset) {
        if (on(usersLoading)) return;
        usersLoading.setValue(true);
        usersError.setValue(null);
        String after = reset ? null : usersNext.getValue();
        Task<UsersPage> task;
        try {
            task = repo.listUsersTask(usersSearch, after);
        } catch (RuntimeException e) {
            usersError.setValue(messageOf(e));
            usersLoading.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    UsersPage page = t.getResult();
                    if (reset) {
                        users.setValue(page.getUsers());
                    } else {
                        List<AdminUser> merged = new ArrayList<>(users.getValue());
                        merged.addAll(page.getUsers());
                        Set<String> seen = new HashSet<>();
                        List<AdminUser> distinct = new ArrayList<>();
                        for (AdminUser u : merged) if (seen.add(u.getUid())) distinct.add(u); // distinctBy { it.uid }
                        users.setValue(distinct);
                    }
                    usersNext.setValue(page.getNext());
                } else {
                    usersError.setValue(messageOf(t.getException()));
                }
            } finally {
                usersLoading.setValue(false);
            }
        });
    }

    public void setRole(AdminUser user, Role role) {
        run("Rôle modifié. L'utilisateur doit se reconnecter.", () -> TaskUtils.map(repo.setRoleTask(user.getUid(), role), r -> {
            List<AdminUser> updated = new ArrayList<>();
            for (AdminUser u : users.getValue()) {
                updated.add(u.getUid().equals(user.getUid())
                        ? new AdminUser(u.getUid(), u.getName(), u.getEmail(), role, u.getFiliere())
                        : u);
            }
            users.setValue(updated);
            return (Void) null;
        }));
    }

    // --- Journal d'audit ---

    public void loadAudit(final boolean reset) {
        if (on(auditLoading)) return;
        auditLoading.setValue(true);
        auditError.setValue(null);
        Task<AuditPage> task;
        try {
            task = repo.auditPageTask(reset ? null : auditCursor.getValue());
        } catch (RuntimeException e) {
            auditError.setValue(FirebaseErrors.toFrenchMessage(e));
            auditLoading.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    AuditPage page = t.getResult();
                    if (reset) {
                        audit.setValue(page.getEntries());
                    } else {
                        List<AuditEntry> merged = new ArrayList<>(audit.getValue());
                        merged.addAll(page.getEntries());
                        Set<String> seen = new HashSet<>();
                        List<AuditEntry> distinct = new ArrayList<>();
                        for (AuditEntry e : merged) if (seen.add(e.getId())) distinct.add(e); // distinctBy { it.id }
                        audit.setValue(distinct);
                    }
                    auditCursor.setValue(page.getCursor());
                    auditMore.setValue(page.getHasMore());
                } else {
                    auditError.setValue(FirebaseErrors.toFrenchMessage(t.getException()));
                }
            } finally {
                auditLoading.setValue(false);
            }
        });
    }

    // --- Détails : demandes de covoiturage, présences ---

    public void clearDetails() {
        rideOverview.setValue(null);
        attendance.setValue(null);
    }

    public void openRide(String rideId) {
        run(null, () -> TaskUtils.map(repo.rideOverviewTask(rideId), overview -> {
            rideOverview.setValue(overview);
            return (Void) null;
        }));
    }

    public void openAttendance(String eventId, String title) {
        run(null, () -> TaskUtils.map(repo.eventAttendanceTask(eventId), att -> {
            attendance.setValue(new Tuple2<>(title, att));
            return (Void) null;
        }));
    }

    @Override
    protected void onCleared() {
        rowsGeneration++;
        removeRowsRegistration();
    }
}
