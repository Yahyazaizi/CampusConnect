package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.functions.FirebaseFunctions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Conversations privées.
 * - Lecture temps réel par écouteurs Firestore (les règles n'autorisent que les participants).
 * - Création / ouverture : Cloud Function openConversation (liste de participants contrôlée par le serveur).
 * - Envoi : écriture Firestore {senderId = uid connecté, text, createdAt = horodatage serveur}, validée par les règles ;
 *   le serveur met ensuite à jour le résumé, les non-lus et envoie la notification.
 */
public class ChatRepository {
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;
    private final FirebaseFunctions functions;

    public ChatRepository() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance(), FirebaseFunctions.getInstance());
    }

    public ChatRepository(FirebaseFirestore db, FirebaseAuth auth, FirebaseFunctions functions) {
        this.db = db;
        this.auth = auth;
        this.functions = functions;
    }

    public String getUid() {
        FirebaseUser u = auth.getCurrentUser();
        return u == null || u.getUid() == null ? "" : u.getUid();
    }

    private DocumentReference convDoc(String id) {
        return db.collection("conversations").document(id);
    }

    private CollectionReference messages(String id) {
        return convDoc(id).collection("messages");
    }

    /** Mes conversations (requête array-contains : exigée par les règles ; tri fait côté app, pas d'index composite). */
    public ListenerRegistration listenConversations(final Listener<Loaded<Conversation>> listener) {
        return db.collection("conversations").whereArrayContains("participants", getUid()).addSnapshotListener((snap, error) -> {
            if (error != null) {
                listener.onError(error);
                return;
            }
            int skipped = 0;
            List<Conversation> items = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot d : snap.getDocuments()) {
                    Conversation c = null;
                    try {
                        c = d.toObject(Conversation.class);
                    } catch (Exception ignored) {
                        // document illisible : ignoré et compté
                    }
                    if (c == null) skipped++; else items.add(c);
                }
            }
            listener.onValue(new Loaded<>(items, skipped));
        });
    }

    public ListenerRegistration listenConversation(String id, final Listener<Conversation> listener) {
        return convDoc(id).addSnapshotListener((snap, error) -> {
            if (error != null) {
                listener.onError(error);
                return;
            }
            Conversation c = null;
            if (snap != null && snap.exists()) {
                try {
                    c = snap.toObject(Conversation.class);
                } catch (Exception ignored) {
                    // illisible : traité comme absent
                }
            }
            listener.onValue(c);
        });
    }

    @Nullable
    private static PrivateMessage parse(DocumentSnapshot d) {
        try {
            return d.toObject(PrivateMessage.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
        } catch (Exception e) {
            return null;
        }
    }

    /** Les {@code limit} derniers messages, en temps réel. */
    public ListenerRegistration listenLatestMessages(String id, final Listener<Loaded<PrivateMessage>> listener) {
        return listenLatestMessages(id, ChatLimits.PAGE_SIZE, listener);
    }

    public ListenerRegistration listenLatestMessages(String id, int limit, final Listener<Loaded<PrivateMessage>> listener) {
        return messages(id).orderBy("createdAt", Query.Direction.DESCENDING).limit((long) limit).addSnapshotListener((snap, error) -> {
            if (error != null) {
                listener.onError(error);
                return;
            }
            int skipped = 0;
            List<PrivateMessage> items = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot d : snap.getDocuments()) {
                    PrivateMessage m = parse(d);
                    if (m == null) skipped++; else items.add(m);
                }
            }
            listener.onValue(new Loaded<>(items, skipped));
        });
    }

    /** Messages antérieurs à {@code before} (le plus ancien déjà chargé). */
    public Task<MessagePage> olderMessagesTask(String id, PrivateMessage before) {
        return olderMessagesTask(id, before, ChatLimits.PAGE_SIZE);
    }

    public Task<MessagePage> olderMessagesTask(String id, PrivateMessage before, final int limit) {
        Timestamp ts = before.getCreatedAt();
        if (ts == null) return Tasks.forResult(new MessagePage(Collections.<PrivateMessage>emptyList(), false, 0));
        Task<com.google.firebase.firestore.QuerySnapshot> query = messages(id)
                .orderBy("createdAt", Query.Direction.DESCENDING).orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
                .startAfter(ts, before.getId()).limit((long) limit).get();
        return TaskUtils.map(query, snap -> {
            int skipped = 0;
            List<PrivateMessage> items = new ArrayList<>();
            for (DocumentSnapshot d : snap.getDocuments()) {
                PrivateMessage m = parse(d);
                if (m == null) skipped++; else items.add(m);
            }
            return new MessagePage(items, snap.size() >= limit, skipped);
        });
    }

    /**
     * Envoie un message. Retour immédiat (le message apparaît localement, même hors ligne) ; {@code onError} est appelé
     * si le serveur le refuse (règles).
     */
    public void send(String conversationId, String text, final Consumer<Throwable> onError) {
        Map<String, Object> data = new HashMap<>();
        data.put("senderId", getUid());
        data.put("text", text);
        data.put("createdAt", FieldValue.serverTimestamp());
        messages(conversationId).document().set(data).addOnFailureListener(e -> onError.accept(e));
    }

    /** Remet à zéro MON compteur de non-lus (seule modification autorisée par les règles). */
    public Task<Void> markReadTask(String conversationId) {
        return convDoc(conversationId).update("unread." + getUid(), 0L);
    }

    /** Crée ou ouvre la conversation avec {@code otherUid} ; renvoie son identifiant. */
    public Task<String> openConversationTask(String otherUid) {
        Map<String, Object> args = new HashMap<>();
        args.put("otherUid", otherUid);
        return functions.getHttpsCallable("openConversation").call(args).continueWithTask(t -> {
            if (!t.isSuccessful()) return TaskUtils.<String>failed(t);
            Object data = t.getResult().getData();
            Object id = data instanceof Map ? ((Map<?, ?>) data).get("conversationId") : null;
            if (id instanceof String && Texts.isNotBlank((String) id)) return Tasks.forResult((String) id);
            return Tasks.<String>forException(new IllegalStateException("Réponse inattendue du serveur"));
        });
    }

    /** Recherche d'un étudiant dans l'annuaire par préfixe de nom normalisé (sans moi). */
    public Task<List<DirectoryEntry>> searchDirectoryTask(String prefix) {
        return searchDirectoryTask(prefix, 20);
    }

    public Task<List<DirectoryEntry>> searchDirectoryTask(String prefix, final int limit) {
        Task<com.google.firebase.firestore.QuerySnapshot> query = db.collection("directory").orderBy("nameLower")
                .startAt(prefix).endAt(prefix + "\uf8ff").limit((long) limit + 1).get();
        return TaskUtils.map(query, snap -> {
            String me = getUid();
            List<DirectoryEntry> out = new ArrayList<>();
            for (DocumentSnapshot d : snap.getDocuments()) {
                try {
                    DirectoryEntry e = d.toObject(DirectoryEntry.class);
                    if (e != null && !e.getUid().equals(me)) out.add(e);
                } catch (Exception ignored) {
                    // entrée illisible : ignorée
                }
                if (out.size() >= limit) break;
            }
            return out;
        });
    }
}
