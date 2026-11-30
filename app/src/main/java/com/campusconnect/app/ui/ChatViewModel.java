package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.CampusRepository;
import com.campusconnect.app.data.ChatMessage;
import com.campusconnect.app.data.Texts;
import java.util.List;

public class ChatViewModel extends ViewModel {
    private static final String ROOM_ID = "general";

    private final CampusRepository repo;
    private final ListenerLiveData<ChatMessage> messages;

    public ChatViewModel() {
        this(new CampusRepository());
    }

    public ChatViewModel(CampusRepository repo) {
        this.repo = repo;
        this.messages = new ListenerLiveData<>(l -> repo.listenMessages(ROOM_ID, l));
    }

    public LiveData<List<ChatMessage>> getMessages() {
        return messages;
    }

    public String getUid() {
        return repo.currentUid();
    }

    public void send(String text) {
        if (Texts.isBlank(text)) return;
        try {
            repo.sendMessageTask(ROOM_ID, text); // comme runCatching : l'échec est ignoré
        } catch (RuntimeException ignored) {
        }
    }
}
