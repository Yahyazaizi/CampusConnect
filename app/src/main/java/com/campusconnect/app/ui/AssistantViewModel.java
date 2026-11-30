package com.campusconnect.app.ui;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.AiRepository;
import com.campusconnect.app.data.AssistantErrorKind;
import com.campusconnect.app.data.AssistantErrors;
import com.campusconnect.app.data.AssistantException;
import com.campusconnect.app.data.AssistantFailure;
import com.campusconnect.app.data.AssistantLang;
import com.campusconnect.app.data.AssistantMessage;
import com.campusconnect.app.data.AssistantReply;
import com.campusconnect.app.data.AssistantRole;
import com.campusconnect.app.data.ChatLogic;
import com.campusconnect.app.data.ChatSummary;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.data.Tuple2;
import com.google.android.gms.tasks.Task;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** État de la conversation avec l'assistant. Une instance par utilisateur (voir la clé dans MainScaffold). */
public class AssistantViewModel extends ViewModel {
    static final long COOLDOWN_TICK_MS = 1_000L;

    private final AiRepository ai;

    private final MutableLiveData<AssistantLang> lang;
    /** Remplace {@code mutableStateListOf} : une nouvelle liste est publiée à chaque modification. */
    private final MutableLiveData<List<AssistantMessage>> messages = new MutableLiveData<>(Collections.<AssistantMessage>emptyList());
    private final MutableLiveData<Boolean> thinking = new MutableLiveData<>(false);
    private final MutableLiveData<AssistantFailure> failure = new MutableLiveData<>(null);
    /** Secondes restantes avant de pouvoir reposer une question (limite de cadence imposée par le serveur). */
    private final MutableLiveData<Integer> cooldownSec = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> remaining = new MutableLiveData<>(null);
    private final ListenerLiveData<ChatSummary> chats;

    private String chatId = null;
    private Tuple2<String, String> pending = null;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable cooldownTick;

    public AssistantViewModel() {
        this(new AiRepository());
    }

    public AssistantViewModel(AiRepository ai) {
        this.ai = ai;
        this.lang = new MutableLiveData<>("ar".equals(Locale.getDefault().getLanguage()) ? AssistantLang.AR : AssistantLang.FR);
        this.chats = new ListenerLiveData<>(ai::listenChats);
    }

    public LiveData<AssistantLang> getLang() { return lang; }
    public LiveData<List<AssistantMessage>> getMessages() { return messages; }
    public LiveData<Boolean> isThinking() { return thinking; }
    public LiveData<AssistantFailure> getFailure() { return failure; }
    public LiveData<Integer> getCooldownSec() { return cooldownSec; }
    public LiveData<Integer> getRemaining() { return remaining; }
    public LiveData<List<ChatSummary>> getChats() { return chats; }

    private boolean isThinkingNow() { return Boolean.TRUE.equals(thinking.getValue()); }
    private int cooldownNow() { Integer c = cooldownSec.getValue(); return c == null ? 0 : c; }

    public void setLanguage(AssistantLang l) {
        lang.setValue(l);
    }

    public void ask(String text) {
        ask(text, null);
    }

    public void ask(String text, String topic) {
        String question = Texts.trim(text);
        if (!ChatLogic.canSend(question, isThinkingNow(), cooldownNow())) return;
        failure.setValue(null);
        append(new AssistantMessage(AssistantRole.USER, question, System.currentTimeMillis()));
        send(question, topic);
    }

    /** Renvoie la dernière question restée sans réponse, sans la réafficher une seconde fois. */
    public void retry() {
        Tuple2<String, String> p = pending;
        if (p == null) return;
        if (isThinkingNow() || cooldownNow() > 0) return;
        failure.setValue(null);
        send(p.getFirst(), p.getSecond());
    }

    private void append(AssistantMessage m) {
        List<AssistantMessage> next = new ArrayList<>(messages.getValue());
        next.add(m);
        messages.setValue(next);
    }

    private void send(String question, String topic) {
        pending = new Tuple2<>(question, topic);
        thinking.setValue(true);
        Task<AssistantReply> task;
        try {
            task = ai.askTask(question, AssistantLang.detect(question, lang.getValue()), chatId, topic);
        } catch (RuntimeException e) {
            fail(AssistantErrors.unknown(lang.getValue()));
            thinking.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    AssistantReply reply = t.getResult();
                    if (!Texts.isBlank(reply.getChatId())) chatId = reply.getChatId();
                    remaining.setValue(reply.getRemaining());
                    append(new AssistantMessage(AssistantRole.ASSISTANT, reply.getText(), System.currentTimeMillis(),
                            reply.getStatus(), reply.getSources(), reply.getReferral()));
                    pending = null;
                } else if (t.getException() instanceof AssistantException) {
                    fail(((AssistantException) t.getException()).getFailure());
                } else {
                    fail(AssistantErrors.unknown(lang.getValue()));
                }
            } finally {
                thinking.setValue(false);
            }
        });
    }

    private void fail(AssistantFailure f) {
        failure.setValue(f);
        if (!f.getRetryable()) pending = null; // inutile de proposer « Réessayer » pour une limite quotidienne ou une configuration absente
        if (f.getKind() == AssistantErrorKind.RATE_LIMIT && f.getRetryAfterSec() > 0) startCooldown(f.getRetryAfterSec());
    }

    private void startCooldown(int seconds) {
        cancelCooldown();
        cooldownSec.setValue(seconds);
        cooldownTick = new Runnable() {
            @Override public void run() {
                if (cooldownTick != this) return;
                cooldownSec.setValue(cooldownNow() - 1);
                if (cooldownNow() > 0) handler.postDelayed(this, COOLDOWN_TICK_MS);
                else cooldownTick = null;
            }
        };
        if (seconds > 0) handler.postDelayed(cooldownTick, COOLDOWN_TICK_MS);
    }

    private void cancelCooldown() {
        if (cooldownTick != null) {
            handler.removeCallbacks(cooldownTick);
            cooldownTick = null;
        }
    }

    public void newChat() {
        if (isThinkingNow()) return;
        messages.setValue(Collections.<AssistantMessage>emptyList());
        chatId = null;
        pending = null;
        failure.setValue(null);
    }

    public void openChat(String id) {
        if (isThinkingNow()) return;
        Task<List<AssistantMessage>> task;
        try {
            task = ai.loadChatTask(id);
        } catch (RuntimeException e) {
            failure.setValue(AssistantErrors.network(lang.getValue()));
            return;
        }
        task.addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                messages.setValue(new ArrayList<>(t.getResult()));
                chatId = id;
                pending = null;
                failure.setValue(null);
            } else {
                failure.setValue(AssistantErrors.network(lang.getValue()));
            }
        });
    }

    public void deleteChat(String id) {
        ai.deleteChat(id);
        if (id.equals(chatId)) newChat();
    }

    public void dismissFailure() {
        failure.setValue(null);
    }

    @Override
    protected void onCleared() {
        cancelCooldown();
    }
}
