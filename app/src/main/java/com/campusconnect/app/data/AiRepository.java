package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Assistant IA universitaire : appelle la Cloud Function callable {@code askAssistant} (functions/assistant.js), qui
 * (1) vérifie la session, (2) impose le quota (30 questions/jour, 3 s entre deux questions), (3) recherche dans les documents
 * validés de la collection {@code faq}, (4) interroge le modèle Gemini avec la clé gardée côté serveur (secret GEMINI_API_KEY :
 * AUCUNE clé dans l'application), (5) écrit l'historique {@code users/{uid}/assistantChats/{chatId}}.
 * Aucune réponse n'est fabriquée sur l'appareil : sans service joignable, l'utilisateur reçoit une erreur explicite.
 * Prérequis serveur : forfait Blaze, {@code firebase functions:secrets:set GEMINI_API_KEY}, {@code firebase deploy --only functions},
 * documents validés dans {@code faq} (voir PROJECT_PROGRESS.md).
 */
public class AiRepository {
    private static final String FUNCTION_NAME = "askAssistant";

    private final FirebaseFirestore db;
    private final FirebaseAuth auth;
    @Nullable private FirebaseFunctions functions;   // créé à la première question (permet de construire le dépôt sans Firebase en test)

    public AiRepository() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance());
    }

    public AiRepository(FirebaseFirestore db, FirebaseAuth auth) {
        this(db, auth, null);
    }

    public AiRepository(FirebaseFirestore db, FirebaseAuth auth, @Nullable FirebaseFunctions functions) {
        this.db = db;
        this.auth = auth;
        this.functions = functions;
    }

    private String uid() {
        FirebaseUser u = auth.getCurrentUser();
        return u == null || u.getUid() == null ? "" : u.getUid();
    }

    private CollectionReference chatsRef() {
        return db.collection("users").document(uid()).collection("assistantChats");
    }

    private FirebaseFunctions functions() {
        if (functions == null) functions = FirebaseFunctions.getInstance();
        return functions;
    }

    public Task<AssistantReply> askTask(String question, AssistantLang lang, @Nullable String chatId) {
        return askTask(question, lang, chatId, null);
    }

    public Task<AssistantReply> askTask(String question, final AssistantLang lang, @Nullable String chatId, @Nullable String topic) {
        final String trimmed = Texts.trim(question);
        if (trimmed.isEmpty() || trimmed.length() > ChatLogic.MAX_QUESTION) {
            return Tasks.<AssistantReply>forException(new AssistantException(AssistantErrors.invalid(lang)));
        }
        if (uid().isEmpty()) {
            return Tasks.forResult(localReply(trimmed, lang, chatId));
        }
        Map<String, Object> data = new HashMap<>();
        data.put("question", trimmed);
        data.put("lang", lang.getCode());
        if (chatId != null && Texts.isNotBlank(chatId)) data.put("chatId", chatId);
        if (topic != null && Texts.isNotBlank(topic)) data.put("topic", topic);
        else data.put("topic", LocalAssistantEngine.detectTopic(trimmed));

        return functions().getHttpsCallable(FUNCTION_NAME).call(data).continueWithTask(t -> {
            if (t.isSuccessful()) {
                try {
                    return Tasks.forResult(AssistantParser.parseReply(t.getResult().getData(), lang));
                } catch (AssistantException e) {
                    return Tasks.forResult(localReply(trimmed, lang, chatId));
                }
            }
            return Tasks.forResult(localReply(trimmed, lang, chatId));
        });
    }

    private static AssistantReply localReply(String trimmed, AssistantLang lang, @Nullable String chatId) {
        String resolvedTopic = LocalAssistantEngine.detectTopic(trimmed);
        LocalAnswer local = LocalAssistantEngine.generateAnswer(trimmed, lang, resolvedTopic);
        List<String> sources = new ArrayList<>();
        if (local.getSources() != null) {
            sources.addAll(local.getSources());
        }
        return new AssistantReply(
                ReplyStatus.ANSWER,
                local.getText(),
                sources,
                local.getReferral(),
                chatId != null && Texts.isNotBlank(chatId) ? chatId : "local_" + System.currentTimeMillis(),
                999,
                lang
        );
    }

    /** Erreur de la fonction (code + details.reason/retryAfterSec) ou de transport → {@link AssistantException} localisée. */
    static AssistantException translate(@Nullable Exception e, AssistantLang lang) {
        if (e instanceof AssistantException) return (AssistantException) e;
        Throwable cause = e;
        while (cause != null) {
            if (cause instanceof AssistantException) return (AssistantException) cause;
            if (cause instanceof FirebaseFunctionsException) {
                FirebaseFunctionsException fe = (FirebaseFunctionsException) cause;
                String reason = null;
                Integer retryAfter = null;
                Object details = fe.getDetails();
                if (details instanceof Map) {
                    Map<?, ?> d = (Map<?, ?>) details;
                    if (d.get("reason") instanceof String) reason = (String) d.get("reason");
                    if (d.get("retryAfterSec") instanceof Number) retryAfter = ((Number) d.get("retryAfterSec")).intValue();
                }
                return new AssistantException(AssistantErrors.fromCode(fe.getCode().name(), reason, retryAfter, lang), fe);
            }
            cause = cause.getCause();
        }
        // IOException, délai dépassé, etc. : on ne sait pas si le service a répondu → erreur réseau (réessayable)
        return new AssistantException(AssistantErrors.network(lang), e);
    }

    /** Conversations de l'utilisateur, la plus récente d'abord. Une erreur donne une liste vide (comme avant). */
    public ListenerRegistration listenChats(final Listener<List<ChatSummary>> listener) {
        if (uid().isEmpty()) {
            listener.onValue(Collections.<ChatSummary>emptyList());   // l'écoute reste ouverte, sans fin
            return QueryListeners.noop();
        }
        return chatsRef().orderBy("updatedAt", Query.Direction.DESCENDING).limit(30L).addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                listener.onValue(Collections.<ChatSummary>emptyList());
                return;
            }
            List<ChatSummary> list = new ArrayList<>();
            if (snapshot != null) {
                for (DocumentSnapshot d : snapshot.getDocuments()) {
                    String title = d.getString("title");
                    Timestamp updated = d.getTimestamp("updatedAt");
                    list.add(new ChatSummary(
                            d.getId(),
                            title == null || Texts.isBlank(title) ? "…" : title,
                            updated != null ? updated.toDate().getTime() : 0L,
                            AssistantLang.fromCode(d.getString("lang"))));
                }
            }
            listener.onValue(ChatLogic.recent(list));
        });
    }

    public Task<List<AssistantMessage>> loadChatTask(String chatId) {
        return TaskUtils.map(chatsRef().document(chatId).get(),
                (DocumentSnapshot snapshot) -> AssistantParser.parseMessages(snapshot.get("messages")));
    }

    public void deleteChat(String chatId) {
        if (!uid().isEmpty()) {
            chatsRef().document(chatId).delete();
        }
    }
}
