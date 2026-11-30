package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AnnouncementRepository {
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public AnnouncementRepository() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance());
    }

    public AnnouncementRepository(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    private CollectionReference announcements() {
        return db.collection("announcements");
    }

    private String uid() {
        FirebaseUser u = auth.getCurrentUser();
        return u == null || u.getUid() == null ? "" : u.getUid();
    }

    private String authorName() {
        FirebaseUser u = auth.getCurrentUser();
        String display = u == null ? null : u.getDisplayName();
        if (display != null && Texts.isNotBlank(display)) return display;
        String email = u == null ? null : u.getEmail();
        if (email == null) return "";
        int at = email.indexOf('@');
        return at < 0 ? email : email.substring(0, at);
    }

    private CollectionReference statesCol() {
        return db.collection("users").document(uid()).collection("announcementStates");
    }

    // --- Lecture paginée (plus récentes d'abord) ---

    public Task<AnnouncementPage> firstPageTask(int pageSize) {
        return pageTask(null, pageSize);
    }

    public Task<AnnouncementPage> nextPageTask(DocumentSnapshot cursor, int pageSize) {
        return pageTask(cursor, pageSize);
    }

    private Task<AnnouncementPage> pageTask(@Nullable DocumentSnapshot cursor, final int pageSize) {
        Query q = announcements().orderBy("createdAt", Query.Direction.DESCENDING).limit((long) pageSize);
        if (cursor != null) q = q.startAfter(cursor);
        return TaskUtils.map(q.get(), (QuerySnapshot snap) -> {
            int skipped = 0;
            List<Announcement> items = new ArrayList<>();
            List<DocumentSnapshot> docs = snap.getDocuments();
            for (DocumentSnapshot d : docs) {
                Announcement a = null;
                try {
                    a = d.toObject(Announcement.class);
                } catch (Exception ignored) {
                    // document illisible : ignoré et compté
                }
                if (a == null) skipped++; else items.add(a);
            }
            DocumentSnapshot last = docs.isEmpty() ? null : docs.get(docs.size() - 1);
            return new AnnouncementPage(items, last, snap.size() >= pageSize, skipped);
        });
    }

    /** Annonces urgentes (requête d'égalité simple : aucun index composite). Filtrage de l'expiration côté app. */
    public Task<List<Announcement>> urgentTask() {
        return TaskUtils.map(
                announcements().whereEqualTo("priority", AnnouncementPriority.URGENTE.name()).limit(30L).get(),
                (QuerySnapshot snap) -> {
                    List<Announcement> out = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        try {
                            Announcement a = d.toObject(Announcement.class);
                            if (a != null) out.add(a);
                        } catch (Exception ignored) {
                            // document illisible : ignoré
                        }
                    }
                    return out;
                });
    }

    /** Une annonce par identifiant ; toute erreur (réseau, droits, document illisible) donne null, comme avant. */
    public Task<Announcement> getTask(String id) {
        return announcements().document(id).get().continueWithTask(t -> {
            if (!t.isSuccessful()) return Tasks.<Announcement>forResult(null);
            try {
                return Tasks.forResult(t.getResult().toObject(Announcement.class));
            } catch (Exception e) {
                return Tasks.<Announcement>forResult(null);
            }
        });
    }

    // --- Lu / favoris (par utilisateur, synchronisés entre appareils) ---

    public ListenerRegistration listenStates(final Listener<Map<String, AnnouncementState>> listener) {
        if (Texts.isBlank(uid())) {
            listener.onValue(Collections.<String, AnnouncementState>emptyMap());
            listener.onComplete();
            return QueryListeners.noop();
        }
        return statesCol().addSnapshotListener((snap, error) -> {
            if (error != null) {
                listener.onError(error);
                return;
            }
            Map<String, AnnouncementState> map = new LinkedHashMap<>();
            if (snap != null) {
                for (DocumentSnapshot d : snap.getDocuments()) {
                    try {
                        AnnouncementState s = d.toObject(AnnouncementState.class);
                        map.put(d.getId(), s != null ? s : new AnnouncementState());
                    } catch (Exception ignored) {
                        // état illisible : ignoré
                    }
                }
            }
            listener.onValue(map);
        });
    }

    public Task<Void> setReadTask(String id, boolean read) {
        Map<String, Object> data = new HashMap<>();
        data.put("read", read);
        data.put("readAt", read ? FieldValue.serverTimestamp() : null);
        return statesCol().document(id).set(data, SetOptions.merge());
    }

    public Task<Void> setFavoriteTask(String id, boolean favorite) {
        Map<String, Object> data = new HashMap<>();
        data.put("favorite", favorite);
        return statesCol().document(id).set(data, SetOptions.merge());
    }

    public Task<Void> markAllReadTask(List<String> ids) {
        Task<Void> chain = Tasks.forResult(null);
        for (int from = 0; from < ids.size(); from += 400) {
            final List<String> chunk = new ArrayList<>(ids.subList(from, Math.min(from + 400, ids.size())));
            chain = chain.onSuccessTask(x -> {
                WriteBatch batch = db.batch();
                for (String id : chunk) {
                    Map<String, Object> data = new HashMap<>();
                    data.put("read", true);
                    data.put("readAt", FieldValue.serverTimestamp());
                    batch.set(statesCol().document(id), data, SetOptions.merge());
                }
                return batch.commit();
            });
        }
        return chain;
    }

    // --- Écriture : administrateurs uniquement (firestore.rules vérifie le claim, l'auteur et les champs) ---

    public Task<Void> publishTask(AnnouncementForm form, @Nullable Long expiresAtMillis) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("title", Texts.trim(form.getTitle()));
        data.put("body", Texts.trim(form.getBody()));
        data.put("category", form.getCategory());
        data.put("priority", form.getPriority());
        data.put("createdAt", FieldValue.serverTimestamp());   // doit égaler l'heure du serveur (règles)
        data.put("authorId", uid());
        data.put("authorName", authorName());
        if (expiresAtMillis != null) data.put("expiresAt", new Timestamp(new Date(expiresAtMillis)));
        return TaskUtils.done(announcements().add(data));
    }

    /** Modifie une annonce. `createdAt` et `authorId` ne changent pas (sauf pose de l'auteur sur une ancienne annonce). */
    public Task<Void> updateTask(Announcement existing, AnnouncementForm form, @Nullable Long expiresAtMillis) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("title", Texts.trim(form.getTitle()));
        data.put("body", Texts.trim(form.getBody()));
        data.put("category", form.getCategory());
        data.put("priority", form.getPriority());
        data.put("updatedAt", FieldValue.serverTimestamp());
        data.put("expiresAt", expiresAtMillis != null ? new Timestamp(new Date(expiresAtMillis)) : FieldValue.delete());
        if (Texts.isBlank(existing.getAuthorId())) {   // ancienne annonce sans auteur : le premier admin qui la modifie la signe
            data.put("authorId", uid());
            data.put("authorName", authorName());
        }
        return announcements().document(existing.getId()).update(data);
    }

    public Task<Void> deleteTask(String id) {
        return AdminFunctions.deleteContent("announcements", id);   // fonction admin journalisée (les règles interdisent la suppression directe)
    }
}
