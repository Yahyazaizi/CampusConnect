package com.campusconnect.app.data;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageMetadata;
import com.google.firebase.storage.StorageReference;
import java.util.HashMap;
import java.util.Map;

public class ProfileRepository {
    private static final long MAX_PHOTO_BYTES = 3L * 1024 * 1024;

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final FirebaseStorage storage;

    public ProfileRepository() {
        this(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance(), FirebaseStorage.getInstance());
    }

    public ProfileRepository(FirebaseAuth auth, FirebaseFirestore db, FirebaseStorage storage) {
        this.auth = auth;
        this.db = db;
        this.storage = storage;
    }

    private String uid() {
        FirebaseUser u = auth.getCurrentUser();
        return u == null || u.getUid() == null ? "" : u.getUid();
    }

    /** Profil de l'utilisateur connecté, en temps réel (null si absent). */
    public ListenerRegistration listenProfile(final Listener<UserProfile> listener) {
        String id = uid();
        if (Texts.isBlank(id)) {
            listener.onValue(null);
            listener.onComplete();
            return QueryListeners.noop();
        }
        return db.collection("users").document(id).addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                listener.onError(error);
                return;
            }
            listener.onValue(snapshot == null ? null : snapshot.toObject(UserProfile.class));
        });
    }

    /**
     * Met à jour uniquement les champs modifiables. `role`, `uid`, `email` et `createdAt`
     * ne sont jamais envoyés (et les règles Firestore les refuseraient de toute façon).
     */
    public Task<Void> updateProfileTask(String nom, String prenom, String filiere, int anneeEtude, String groupe) {
        String id = uid();
        if (Texts.isBlank(id)) return Tasks.<Void>forException(new IllegalStateException("Non connecté"));
        final String full = Texts.trim(prenom) + " " + Texts.trim(nom);
        Map<String, Object> fields = new HashMap<>();
        fields.put("nom", Texts.trim(nom));
        fields.put("prenom", Texts.trim(prenom));
        fields.put("name", full);
        fields.put("filiere", Texts.trim(filiere));
        fields.put("anneeEtude", anneeEtude);
        fields.put("groupe", Texts.trim(groupe));
        return db.collection("users").document(id).update(fields).continueWithTask(t -> {
            if (!t.isSuccessful()) return TaskUtils.<Void>failed(t);
            FirebaseUser current = auth.getCurrentUser();
            if (current == null) return Tasks.forResult((Void) null);
            // L'échec de la mise à jour du nom d'affichage Auth est ignoré (équivalent de runCatching).
            return current.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(full).build())
                    .continueWithTask(t2 -> Tasks.forResult((Void) null));
        });
    }

    /** Envoie la photo (JPEG déjà compressé) dans Firebase Storage et enregistre son URL dans le profil. */
    public Task<Void> uploadPhotoTask(byte[] jpeg) {
        final String id = uid();
        if (Texts.isBlank(id)) return Tasks.<Void>forException(new IllegalStateException("Non connecté"));
        final StorageReference ref = storage.getReference().child("profile_photos/" + id + "/avatar.jpg");
        StorageMetadata metadata = new StorageMetadata.Builder().setContentType("image/jpeg").build();
        return ref.putBytes(jpeg, metadata)
                .continueWithTask(t -> t.isSuccessful() ? ref.getDownloadUrl() : TaskUtils.<android.net.Uri>failed(t))
                .continueWithTask(t -> {
                    if (!t.isSuccessful()) return TaskUtils.<Void>failed(t);
                    return db.collection("users").document(id).update("photoUrl", t.getResult().toString());
                });
    }

    /** Télécharge et décode la photo ; null si l'URL est vide. Le décodage se fait hors du thread principal. */
    public Task<Bitmap> loadPhotoTask(String url) {
        if (Texts.isBlank(url)) return Tasks.forResult((Bitmap) null);
        return storage.getReferenceFromUrl(url).getBytes(MAX_PHOTO_BYTES).continueWithTask(TaskUtils.IO, t -> {
            if (!t.isSuccessful()) return TaskUtils.<Bitmap>failed(t);
            byte[] bytes = t.getResult();
            return Tasks.forResult(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
        });
    }
}
