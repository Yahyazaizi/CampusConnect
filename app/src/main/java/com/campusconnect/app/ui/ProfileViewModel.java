package com.campusconnect.app.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.AuthRepository;
import com.campusconnect.app.data.FirebaseErrors;
import com.campusconnect.app.data.ProfileRepository;
import com.campusconnect.app.data.ProfileValidator;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.data.TaskUtils;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.data.UserProfile;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import java.util.Collections;
import java.util.Map;

public class ProfileViewModel extends ViewModel {
    private final ProfileRepository profiles;
    private final AuthRepository auth;

    private final ValueListenerLiveData<UserProfile> profile;
    /** Rôle issu du Custom Claim du jeton : jamais du champ Firestore ni d'un état modifiable par l'utilisateur. */
    private final MutableLiveData<Role> role = new MutableLiveData<>(Role.ETUDIANT);
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> uploading = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>(null);
    private final MutableLiveData<String> error = new MutableLiveData<>(null);
    private final MutableLiveData<Map<String, String>> fieldErrors = new MutableLiveData<>(Collections.<String, String>emptyMap());
    private final MutableLiveData<Bitmap> photo = new MutableLiveData<>(null);

    private String photoLoadedFor = null;

    public ProfileViewModel() {
        this(new ProfileRepository(), new AuthRepository());
    }

    public ProfileViewModel(ProfileRepository profiles, AuthRepository auth) {
        this.profiles = profiles;
        this.auth = auth;
        this.profile = new ValueListenerLiveData<>(profiles::listenProfile);
        refreshRole();
    }

    public LiveData<UserProfile> getProfile() { return profile; }
    public LiveData<Role> getRole() { return role; }
    public LiveData<Boolean> isSaving() { return saving; }
    public LiveData<Boolean> isUploading() { return uploading; }
    public LiveData<String> getMessage() { return message; }
    public LiveData<String> getError() { return error; }
    public LiveData<Map<String, String>> getFieldErrors() { return fieldErrors; }
    public LiveData<Bitmap> getPhoto() { return photo; }

    /** Relit le jeton depuis le serveur (utile juste après un changement de rôle par un administrateur). */
    public void refreshRole() {
        claims(true).addOnCompleteListener(first -> {
            if (first.isSuccessful()) {
                role.setValue(orStudent(first.getResult()));
                return;
            }
            claims(false).addOnCompleteListener(second ->
                    role.setValue(second.isSuccessful() ? orStudent(second.getResult()) : Role.ETUDIANT));
        });
    }

    private Task<Role> claims(boolean forceRefresh) {
        try {
            return auth.roleFromClaimsTask(forceRefresh);
        } catch (RuntimeException e) { // runCatching
            return Tasks.<Role>forException(e);
        }
    }

    private static Role orStudent(Role r) {
        return r == null ? Role.ETUDIANT : r;
    }

    public void save(String nom, String prenom, String filiere, String annee, String groupe) {
        if (Boolean.TRUE.equals(saving.getValue())) return;
        message.setValue(null);
        error.setValue(null);
        Map<String, String> errors = ProfileValidator.validate(nom, prenom, filiere, annee, groupe);
        fieldErrors.setValue(errors);
        if (!errors.isEmpty()) return;
        Integer anneeInt = ProfileValidator.parseAnnee(annee);
        if (anneeInt == null) return;
        saving.setValue(true);
        Task<Void> task;
        try {
            task = profiles.updateProfileTask(nom, prenom, filiere, anneeInt, groupe);
        } catch (RuntimeException e) {
            error.setValue(FirebaseErrors.toFrenchMessage(e));
            saving.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) message.setValue("Profil enregistré ✅");
                else error.setValue(FirebaseErrors.toFrenchMessage(t.getException()));
            } finally {
                saving.setValue(false);
            }
        });
    }

    public void uploadPhoto(Context context, Uri uri) {
        if (Boolean.TRUE.equals(uploading.getValue())) return;
        message.setValue(null);
        error.setValue(null);
        final Context appContext = context.getApplicationContext();
        uploading.setValue(true);
        // Compression hors du thread principal (Dispatchers.IO), la suite reprend sur le thread principal.
        Tasks.call(TaskUtils.IO, () -> ImageUtils.compressToJpeg(appContext, uri)).addOnCompleteListener(compressed -> {
            if (!compressed.isSuccessful()) {
                error.setValue(FirebaseErrors.toFrenchMessage(compressed.getException()));
                uploading.setValue(false);
                return;
            }
            byte[] jpeg = compressed.getResult();
            if (jpeg == null) {
                error.setValue("Impossible de lire cette image.");
                uploading.setValue(false);
                return;
            }
            Task<Void> upload;
            try {
                upload = profiles.uploadPhotoTask(jpeg);
            } catch (RuntimeException e) {
                error.setValue(FirebaseErrors.toFrenchMessage(e));
                uploading.setValue(false);
                return;
            }
            upload.addOnCompleteListener(t -> {
                try {
                    if (t.isSuccessful()) {
                        photoLoadedFor = null; // force le rechargement
                        message.setValue("Photo mise à jour ✅");
                    } else {
                        error.setValue(FirebaseErrors.toFrenchMessage(t.getException()));
                    }
                } finally {
                    uploading.setValue(false);
                }
            });
        });
    }

    public void loadPhoto(String url) {
        loadPhoto(url, false);
    }

    /** Télécharge la photo de profil (une fois par URL, sauf après un nouvel envoi). */
    public void loadPhoto(String url, boolean force) {
        if (Texts.isBlank(url)) {
            photo.setValue(null);
            photoLoadedFor = null;
            return;
        }
        if (!force && url.equals(photoLoadedFor) && photo.getValue() != null) return;
        photoLoadedFor = url;
        Task<Bitmap> task;
        try {
            task = profiles.loadPhotoTask(url);
        } catch (RuntimeException e) {
            return; // runCatching { ... }.getOrNull() ?: photo : la photo actuelle est conservée
        }
        task.addOnCompleteListener(t -> {
            Bitmap loaded = t.isSuccessful() ? t.getResult() : null;
            if (loaded != null) photo.setValue(loaded);
        });
    }

    public void clearMessages() {
        message.setValue(null);
        error.setValue(null);
        fieldErrors.setValue(Collections.<String, String>emptyMap());
    }
}
