package com.campusconnect.app.ui;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.ChatRepository;
import com.campusconnect.app.data.Conversation;
import com.campusconnect.app.data.DirectoryEntry;
import com.campusconnect.app.data.FirebaseErrors;
import com.campusconnect.app.data.Listener;
import com.campusconnect.app.data.Loaded;
import com.campusconnect.app.data.MessagingLogic;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Liste des conversations + recherche d'un étudiant. Un ViewModel par utilisateur (clé = uid dans MainScaffold). */
public class ConversationsViewModel extends ViewModel {
    static final long SEARCH_DEBOUNCE_MS = 300L;

    private final ChatRepository repo;

    private final MutableLiveData<List<Conversation>> conversations = new MutableLiveData<>(Collections.<Conversation>emptyList());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(true);
    private final MutableLiveData<String> error = new MutableLiveData<>(null);
    private final MutableLiveData<Integer> skipped = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> totalUnread = new MutableLiveData<>(0);

    private ListenerRegistration listRegistration;
    private int listGeneration = 0;

    // --- Nouvelle conversation ---
    private final MutableLiveData<String> query = new MutableLiveData<>("");
    private final MutableLiveData<List<DirectoryEntry>> results = new MutableLiveData<>(Collections.<DirectoryEntry>emptyList());
    private final MutableLiveData<Boolean> searching = new MutableLiveData<>(false);
    private final MutableLiveData<String> searchError = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> opening = new MutableLiveData<>(false);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;
    private int searchGeneration = 0;

    public ConversationsViewModel() {
        this(new ChatRepository());
    }

    public ConversationsViewModel(ChatRepository repo) {
        this.repo = repo;
        reload();
    }

    public String getUid() { return repo.getUid(); }

    public LiveData<List<Conversation>> getConversations() { return conversations; }
    public LiveData<Boolean> isLoading() { return loading; }
    public LiveData<String> getError() { return error; }
    public LiveData<Integer> getSkipped() { return skipped; }
    /** Équivalent de {@code val totalUnread: Int get()} : recalculé à chaque nouvelle liste. */
    public LiveData<Integer> getTotalUnread() { return totalUnread; }

    public LiveData<String> getQuery() { return query; }
    public LiveData<List<DirectoryEntry>> getResults() { return results; }
    public LiveData<Boolean> isSearching() { return searching; }
    public LiveData<String> getSearchError() { return searchError; }
    public LiveData<Boolean> isOpening() { return opening; }

    public void reload() {
        final int generation = ++listGeneration;
        if (listRegistration != null) {
            try { listRegistration.remove(); } catch (RuntimeException ignored) { }
            listRegistration = null;
        }
        List<Conversation> current = conversations.getValue();
        loading.setValue(current == null || current.isEmpty());
        error.setValue(null);
        listRegistration = repo.listenConversations(new Listener<Loaded<Conversation>>() {
            @Override public void onValue(Loaded<Conversation> page) {
                if (generation != listGeneration || page == null) return;
                String me = getUid();
                List<Conversation> visible = MessagingLogic.visible(page.getItems(), me);
                conversations.postValue(visible);
                totalUnread.postValue(MessagingLogic.totalUnread(visible, me));
                skipped.postValue(page.getSkipped());
                loading.postValue(false);
                error.postValue(null);
            }
            @Override public void onError(Exception e) {
                if (generation != listGeneration) return;
                error.postValue(FirebaseErrors.toFrenchMessage(e));
                loading.postValue(false);
            }
            @Override public void onComplete() { }
        });
    }

    public void resetSearch() {
        cancelSearch();
        query.setValue("");
        results.setValue(Collections.<DirectoryEntry>emptyList());
        searching.setValue(false);
        searchError.setValue(null);
    }

    private void cancelSearch() {
        searchGeneration++;
        if (pendingSearch != null) {
            handler.removeCallbacks(pendingSearch);
            pendingSearch = null;
        }
    }

    public void onQueryChange(String text) {
        query.setValue(text);
        cancelSearch();
        searchError.setValue(null);
        final String prefix = MessagingLogic.searchPrefix(text);
        if (prefix == null) {
            results.setValue(Collections.<DirectoryEntry>emptyList());
            searching.setValue(false);
            return;
        }
        searching.setValue(true);
        final int generation = searchGeneration;
        pendingSearch = () -> { // évite une requête à chaque frappe
            pendingSearch = null;
            Task<List<DirectoryEntry>> task;
            try {
                task = repo.searchDirectoryTask(prefix);
            } catch (RuntimeException e) {
                searchError.setValue(FirebaseErrors.toFrenchMessage(e));
                searching.setValue(false);
                return;
            }
            task.addOnCompleteListener(t -> {
                if (generation != searchGeneration) return; // recherche annulée par une frappe plus récente
                try {
                    if (t.isSuccessful()) results.setValue(t.getResult());
                    else if (t.getException() != null) searchError.setValue(FirebaseErrors.toFrenchMessage(t.getException()));
                } finally {
                    searching.setValue(false);
                }
            });
        };
        handler.postDelayed(pendingSearch, SEARCH_DEBOUNCE_MS);
    }

    /** Crée ou ouvre la conversation (serveur) puis appelle {@code onReady} avec son identifiant. */
    public void openWith(String otherUid, Consumer<String> onReady) {
        if (Boolean.TRUE.equals(opening.getValue())) return;
        opening.setValue(true);
        Task<String> task;
        try {
            task = repo.openConversationTask(otherUid);
        } catch (RuntimeException e) {
            searchError.setValue(FirebaseErrors.toFrenchMessage(e));
            opening.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    try {
                        onReady.accept(t.getResult());
                    } catch (RuntimeException e) {
                        searchError.setValue(FirebaseErrors.toFrenchMessage(e));
                    }
                } else if (t.getException() != null) {
                    searchError.setValue(FirebaseErrors.toFrenchMessage(t.getException()));
                }
            } finally {
                opening.setValue(false);
            }
        });
    }

    @Override
    protected void onCleared() {
        cancelSearch();
        if (listRegistration != null) {
            try { listRegistration.remove(); } catch (RuntimeException ignored) { }
            listRegistration = null;
        }
    }
}
