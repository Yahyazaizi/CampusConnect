package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.ChatLimits;
import com.campusconnect.app.data.ChatRepository;
import com.campusconnect.app.data.Conversation;
import com.campusconnect.app.data.FirebaseErrors;
import com.campusconnect.app.data.Listener;
import com.campusconnect.app.data.Loaded;
import com.campusconnect.app.data.MessagePage;
import com.campusconnect.app.data.MessagingLogic;
import com.campusconnect.app.data.PrivateMessage;
import com.campusconnect.app.data.Texts;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Une discussion : messages en temps réel (dernière page) + historique paginé vers le passé. */
public class ConversationViewModel extends ViewModel {
    private final String conversationId;
    private final ChatRepository repo;

    private final MutableLiveData<Conversation> conversation = new MutableLiveData<>(null);
    private final MutableLiveData<List<PrivateMessage>> messages = new MutableLiveData<>(Collections.<PrivateMessage>emptyList());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(true);
    private final MutableLiveData<String> error = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> hasMore = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> loadingOlder = new MutableLiveData<>(false);
    private final MutableLiveData<String> sendError = new MutableLiveData<>(null);

    private boolean active = false;
    private boolean marking = false;
    private boolean firstSnapshot = true;
    private final List<ListenerRegistration> registrations = new ArrayList<>();
    private int generation = 0;

    public ConversationViewModel(String conversationId) {
        this(conversationId, new ChatRepository());
    }

    public ConversationViewModel(String conversationId, ChatRepository repo) {
        this.conversationId = conversationId;
        this.repo = repo;
        start();
    }

    public String getConversationId() { return conversationId; }
    public String getUid() { return repo.getUid(); }

    public LiveData<Conversation> getConversation() { return conversation; }
    public LiveData<List<PrivateMessage>> getMessages() { return messages; }
    public LiveData<Boolean> isLoading() { return loading; }
    public LiveData<String> getError() { return error; }
    public LiveData<Boolean> getHasMore() { return hasMore; }
    public LiveData<Boolean> isLoadingOlder() { return loadingOlder; }
    public LiveData<String> getSendError() { return sendError; }

    public void start() {
        final int gen = ++generation;
        removeRegistrations();
        loading.setValue(current(messages).isEmpty());
        error.setValue(null);
        firstSnapshot = current(messages).isEmpty();
        registrations.add(repo.listenConversation(conversationId, new Listener<Conversation>() {
            @Override public void onValue(Conversation c) {
                if (gen != generation) return;
                conversation.setValue(c);
                markReadIfNeeded();
            }
            @Override public void onError(Exception e) {
                if (gen != generation) return;
                error.setValue(FirebaseErrors.toFrenchMessage(e));
                loading.setValue(false);
            }
            @Override public void onComplete() { }
        }));
        registrations.add(repo.listenLatestMessages(conversationId, new Listener<Loaded<PrivateMessage>>() {
            @Override public void onValue(Loaded<PrivateMessage> page) {
                if (gen != generation || page == null) return;
                // Fusion cumulative : les messages plus anciens déjà chargés ne disparaissent jamais.
                messages.setValue(MessagingLogic.merge(current(messages), page.getItems()));
                if (firstSnapshot) {
                    hasMore.setValue(page.getItems().size() >= ChatLimits.PAGE_SIZE);
                    firstSnapshot = false;
                }
                loading.setValue(false);
                error.setValue(null);
                markReadIfNeeded();
            }
            @Override public void onError(Exception e) {
                if (gen != generation) return;
                error.setValue(FirebaseErrors.toFrenchMessage(e));
                loading.setValue(false);
            }
            @Override public void onComplete() { }
        }));
    }

    private static <T> List<T> current(LiveData<List<T>> d) {
        List<T> v = d.getValue();
        return v == null ? Collections.<T>emptyList() : v;
    }

    private void removeRegistrations() {
        for (ListenerRegistration r : registrations) {
            try { r.remove(); } catch (RuntimeException ignored) { }
        }
        registrations.clear();
    }

    /** L'écran est visible : les messages reçus sont marqués comme lus. */
    public void setActive(boolean value) {
        active = value;
        if (value) markReadIfNeeded();
    }

    private void markReadIfNeeded() {
        Conversation c = conversation.getValue();
        if (c == null) return;
        if (!active || marking || MessagingLogic.unreadFor(c, getUid()) == 0) return;
        marking = true;
        Task<Void> task;
        try {
            task = repo.markReadTask(conversationId);
        } catch (RuntimeException e) {
            marking = false; // réessayé au prochain message
            return;
        }
        task.addOnCompleteListener(t -> marking = false); // un échec est réessayé au prochain message
    }

    public void loadOlder() {
        if (!Boolean.TRUE.equals(hasMore.getValue()) || Boolean.TRUE.equals(loadingOlder.getValue())
                || Boolean.TRUE.equals(loading.getValue())) return;
        PrivateMessage oldest = null;
        for (PrivateMessage m : current(messages)) {
            if (m.getCreatedAt() != null) { oldest = m; break; }
        }
        if (oldest == null) return;
        loadingOlder.setValue(true);
        Task<MessagePage> task;
        try {
            task = repo.olderMessagesTask(conversationId, oldest);
        } catch (RuntimeException e) {
            sendError.setValue(FirebaseErrors.toFrenchMessage(e));
            hasMore.setValue(false);
            loadingOlder.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    MessagePage page = t.getResult();
                    messages.setValue(MessagingLogic.merge(current(messages), page.getItems()));
                    hasMore.setValue(page.getHasMore());
                } else {
                    sendError.setValue(FirebaseErrors.toFrenchMessage(t.getException()));
                    hasMore.setValue(false); // évite une boucle ; « Réessayer » relance tout
                }
            } finally {
                loadingOlder.setValue(false);
            }
        });
    }

    /** Retourne true si le texte a été accepté (le champ de saisie peut alors être vidé). */
    public boolean send(String text) {
        String clean = MessagingLogic.cleanText(text);
        if (clean == null) {
            if (Texts.trim(text).length() > ChatLimits.TEXT_MAX) {
                sendError.setValue("Message trop long (" + ChatLimits.TEXT_MAX + " caractères maximum).");
            }
            return false;
        }
        sendError.setValue(null);
        repo.send(conversationId, clean, t -> sendError.postValue(FirebaseErrors.toFrenchMessage(t)));
        return true;
    }

    public void clearSendError() {
        sendError.setValue(null);
    }

    @Override
    protected void onCleared() {
        generation++;
        removeRegistrations();
    }
}
