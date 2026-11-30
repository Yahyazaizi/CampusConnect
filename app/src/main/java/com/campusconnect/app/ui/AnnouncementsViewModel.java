package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.Announcement;
import com.campusconnect.app.data.AnnouncementEngine;
import com.campusconnect.app.data.AnnouncementForm;
import com.campusconnect.app.data.AnnouncementPage;
import com.campusconnect.app.data.AnnouncementQuery;
import com.campusconnect.app.data.AnnouncementRepository;
import com.campusconnect.app.data.AnnouncementState;
import com.campusconnect.app.data.AnnouncementValidator;
import com.campusconnect.app.data.FirebaseErrors;
import com.campusconnect.app.data.Listener;
import com.campusconnect.app.data.Permission;
import com.campusconnect.app.data.Permissions;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.data.Texts;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

public class AnnouncementsViewModel extends ViewModel {
    private static final int PAGE_SIZE = 15;

    private final AnnouncementRepository repo;

    private final MutableLiveData<List<Announcement>> items = new MutableLiveData<>(Collections.<Announcement>emptyList());
    private final MutableLiveData<List<Announcement>> urgentRaw = new MutableLiveData<>(Collections.<Announcement>emptyList());
    private final MutableLiveData<Map<String, AnnouncementState>> states = new MutableLiveData<>(Collections.<String, AnnouncementState>emptyMap());

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(true);
    private final MutableLiveData<Boolean> loadingMore = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> hasMore = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> skipped = new MutableLiveData<>(0);

    private final MutableLiveData<AnnouncementQuery> query = new MutableLiveData<>(new AnnouncementQuery());
    /** Admins : afficher aussi les annonces expirées. */
    private final MutableLiveData<Boolean> showExpired = new MutableLiveData<>(false);

    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<String> adminMessage = new MutableLiveData<>(null);

    /** Annonces ouvertes par lien direct, absentes des pages déjà chargées (valeur null = introuvable). */
    private final MutableLiveData<Map<String, Announcement>> fetched = new MutableLiveData<>(new HashMap<String, Announcement>());

    private DocumentSnapshot cursor = null;
    private final ListenerRegistration statesRegistration;

    public AnnouncementsViewModel() {
        this(new AnnouncementRepository());
    }

    public AnnouncementsViewModel(AnnouncementRepository repo) {
        this.repo = repo;
        refresh();
        this.statesRegistration = repo.listenStates(new Listener<Map<String, AnnouncementState>>() {
            @Override public void onValue(Map<String, AnnouncementState> value) {
                if (value != null) states.setValue(value);
            }
            @Override public void onError(Exception e) { /* lu/favoris indisponibles : la liste reste utilisable */ }
            @Override public void onComplete() { }
        });
    }

    public LiveData<List<Announcement>> getItems() { return items; }
    public LiveData<List<Announcement>> getUrgentRaw() { return urgentRaw; }
    public LiveData<Map<String, AnnouncementState>> getStates() { return states; }
    public LiveData<Boolean> isLoading() { return loading; }
    public LiveData<Boolean> isLoadingMore() { return loadingMore; }
    public LiveData<String> getError() { return error; }
    public LiveData<Boolean> getHasMore() { return hasMore; }
    public LiveData<Integer> getSkipped() { return skipped; }
    public LiveData<AnnouncementQuery> getQuery() { return query; }
    public LiveData<Boolean> getShowExpired() { return showExpired; }
    public void setShowExpired(boolean value) { showExpired.setValue(value); }
    public LiveData<Boolean> isBusy() { return busy; }
    public LiveData<String> getAdminMessage() { return adminMessage; }
    /** Annonces ouvertes par lien direct (à observer pour que {@link #find} / {@link #isMissing} déclenchent la recomposition). */
    public LiveData<Map<String, Announcement>> getFetched() { return fetched; }

    private static boolean on(LiveData<Boolean> d) { return Boolean.TRUE.equals(d.getValue()); }
    private static long now() { return System.currentTimeMillis(); }
    private List<Announcement> itemsNow() { return items.getValue(); }
    private Map<String, AnnouncementState> statesNow() { return states.getValue(); }

    // --- Chargement progressif ---

    public void refresh() {
        loading.setValue(itemsNow().isEmpty());
        error.setValue(null);
        Task<AnnouncementPage> task;
        try {
            task = repo.firstPageTask(PAGE_SIZE);
        } catch (RuntimeException e) {
            error.setValue(FirebaseErrors.toFrenchMessage(e));
            loading.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            if (!t.isSuccessful()) {
                error.setValue(FirebaseErrors.toFrenchMessage(t.getException()));
                loading.setValue(false);
                return;
            }
            AnnouncementPage page = t.getResult();
            items.setValue(AnnouncementEngine.sortNewestFirst(page.getItems()));
            cursor = page.getCursor();
            hasMore.setValue(page.getHasMore());
            skipped.setValue(page.getSkipped());
            // urgentRaw = runCatching { repo.urgent() }.getOrDefault(urgentRaw) ; `loading` retombe après cet appel
            Task<List<Announcement>> urgentTask;
            try {
                urgentTask = repo.urgentTask();
            } catch (RuntimeException e) {
                loading.setValue(false);
                return;
            }
            urgentTask.addOnCompleteListener(u -> {
                try {
                    if (u.isSuccessful() && u.getResult() != null) urgentRaw.setValue(u.getResult());
                } finally {
                    loading.setValue(false);
                }
            });
        });
    }

    public void loadMore() {
        final DocumentSnapshot c = cursor;
        if (!on(hasMore) || on(loadingMore) || on(loading) || c == null) return;
        loadingMore.setValue(true);
        Task<AnnouncementPage> task;
        try {
            task = repo.nextPageTask(c, PAGE_SIZE);
        } catch (RuntimeException e) {
            error.setValue(FirebaseErrors.toFrenchMessage(e));
            hasMore.setValue(false);
            loadingMore.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    AnnouncementPage page = t.getResult();
                    items.setValue(AnnouncementEngine.merge(itemsNow(), page.getItems()));
                    cursor = page.getCursor() != null ? page.getCursor() : c;
                    hasMore.setValue(page.getHasMore());
                    skipped.setValue(skipped.getValue() + page.getSkipped());
                } else {
                    error.setValue(FirebaseErrors.toFrenchMessage(t.getException()));
                    hasMore.setValue(false); // évite une boucle de rechargement ; « Réessayer » relance tout
                }
            } finally {
                loadingMore.setValue(false);
            }
        });
    }

    // --- Recherche et filtres (appliqués aux annonces déjà chargées) ---

    public void updateQuery(AnnouncementQuery q) {
        query.setValue(q);
    }

    public List<Announcement> visible(boolean isAdmin) {
        return AnnouncementEngine.visible(itemsNow(), statesNow(), query.getValue(), now(), isAdmin && on(showExpired));
    }

    public List<Announcement> urgent() {
        return AnnouncementEngine.urgent(AnnouncementEngine.merge(urgentRaw.getValue(), itemsNow()), now());
    }

    /** Équivalent de {@code val unreadCount: Int get()} : recalculé à chaque appel (observer {@link #getItems()} et {@link #getStates()}). */
    public int getUnreadCount() {
        return AnnouncementEngine.unreadCount(itemsNow(), statesNow(), now());
    }

    public Announcement find(String id) {
        for (Announcement a : itemsNow()) if (a.getId().equals(id)) return a;
        for (Announcement a : urgentRaw.getValue()) if (a.getId().equals(id)) return a;
        return fetched.getValue().get(id);
    }

    /** Pour un détail ouvert hors liste : charge l'annonce. {@link #isMissing} reste vrai si elle n'existe pas. */
    public void ensureLoaded(final String id) {
        if (find(id) != null || fetched.getValue().containsKey(id)) return;
        Task<Announcement> task;
        try {
            task = repo.getTask(id);
        } catch (RuntimeException e) {
            return;
        }
        task.addOnCompleteListener(t -> {
            if (!t.isSuccessful()) return; // lecture impossible : l'annonce n'est pas marquée « introuvable »
            Map<String, Announcement> next = new HashMap<>(fetched.getValue());
            next.put(id, t.getResult());
            fetched.setValue(next);
        });
    }

    public boolean isMissing(String id) {
        Map<String, Announcement> f = fetched.getValue();
        if (!f.containsKey(id) || f.get(id) != null) return false;
        for (Announcement a : itemsNow()) if (a.getId().equals(id)) return false;
        return true;
    }

    // --- Lu / favoris (les échecs sont ignorés : runCatching) ---

    public void setRead(String id, boolean read) {
        try { repo.setReadTask(id, read); } catch (RuntimeException ignored) { }
    }

    public void toggleFavorite(String id) {
        AnnouncementState s = statesNow().get(id);
        boolean current = s != null && s.getFavorite();
        try { repo.setFavoriteTask(id, !current); } catch (RuntimeException ignored) { }
    }

    public void markAllRead() {
        List<String> ids = new ArrayList<>();
        for (Announcement a : itemsNow()) {
            AnnouncementState s = statesNow().get(a.getId());
            if (s == null || !s.getRead()) ids.add(a.getId());
        }
        if (ids.isEmpty()) return;
        try { repo.markAllReadTask(ids); } catch (RuntimeException ignored) { }
    }

    // --- Administration (le contrôle de rôle ici est cosmétique : firestore.rules est l'autorité) ---

    public void clearAdminMessage() {
        adminMessage.setValue(null);
    }

    private boolean allowed(Role role) {
        boolean ok = Permissions.has(role, Permission.PUBLISH_ANNOUNCEMENT);
        if (!ok) adminMessage.setValue("Action réservée aux administrateurs.");
        return ok;
    }

    /** Publie (id vide) ou modifie. Renvoie les erreurs de champs ; vide = envoyé (ou refus expliqué par adminMessage). */
    public Map<String, String> save(AnnouncementForm form, Role role, Runnable onSaved) {
        Map<String, String> none = Collections.<String, String>emptyMap();
        if (!allowed(role)) return none;
        Map<String, String> errors = AnnouncementValidator.validate(form, LocalDate.now());
        if (!errors.isEmpty()) return errors;
        final Long expires = AnnouncementValidator.expiresAtMillis(form.getExpires(), ZoneId.systemDefault());
        final Announcement existing = Texts.isBlank(form.getId()) ? null : find(form.getId());
        if (!Texts.isBlank(form.getId()) && existing == null) {
            adminMessage.setValue("Annonce introuvable : actualise la liste.");
            return none;
        }
        launchAdmin(existing == null ? "Annonce publiée ✅" : "Annonce modifiée ✅", onSaved,
                () -> existing == null ? repo.publishTask(form, expires) : repo.updateTask(existing, form, expires));
        return none;
    }

    public void delete(String id, Role role, Runnable onDone) {
        if (!allowed(role)) return;
        launchAdmin("Annonce supprimée.", onDone, () -> repo.deleteTask(id));
    }

    private void launchAdmin(String success, Runnable onSuccess, Callable<Task<?>> block) {
        if (on(busy)) return;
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
                    refresh();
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
        try { statesRegistration.remove(); } catch (RuntimeException ignored) { }
    }
}
