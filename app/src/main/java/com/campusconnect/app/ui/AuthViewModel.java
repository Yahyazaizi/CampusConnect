package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.AuthRepository;
import com.campusconnect.app.data.AuthValidator;
import com.campusconnect.app.data.FirebaseErrors;
import com.campusconnect.app.data.Listener;
import com.campusconnect.app.data.TaskUtils;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.Callable;

public class AuthViewModel extends ViewModel {
    private final AuthRepository repo;

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>(null);
    private final MutableLiveData<String> info = new MutableLiveData<>(null);
    private final MutableLiveData<Map<String, String>> fieldErrors = new MutableLiveData<>(Collections.<String, String>emptyMap());
    /** UID de la session active (null = déconnecté). Piloté par l'écouteur Firebase, pas par l'interface. */
    private final MutableLiveData<String> uid;
    private final MutableLiveData<Boolean> emailVerified;

    private final ListenerRegistration authRegistration;
    /** Équivalent de collectLatest : une nouvelle émission invalide le traitement de la précédente. */
    private int authGeneration = 0;

    public AuthViewModel() {
        this(new AuthRepository());
    }

    public AuthViewModel(AuthRepository repo) {
        this.repo = repo;
        FirebaseUser current = repo.getCurrentUser();
        this.uid = new MutableLiveData<>(current == null ? null : current.getUid());
        this.emailVerified = new MutableLiveData<>(current != null && current.isEmailVerified());
        this.authRegistration = repo.listenAuthState(new Listener<String>() {
            @Override public void onValue(String newUid) { onAuthState(newUid); }
            @Override public void onError(Exception e) { /* l'écouteur Firebase ne signale pas d'erreur */ }
            @Override public void onComplete() { }
        });
    }

    private void onAuthState(String newUid) {
        final int generation = ++authGeneration;
        setOnMain(uid, newUid);
        setOnMain(error, null);
        setOnMain(info, null);
        if (newUid != null) {
            // sécurise le démarrage de session contre tout crash non intercepté (runCatching)
            Task<Void> started;
            try {
                started = TaskUtils.ignoreFailure(repo.onSessionStartedTask());
            } catch (RuntimeException e) {
                started = com.google.android.gms.tasks.Tasks.forResult(null);
            }
            started.addOnCompleteListener(t -> {
                if (generation != authGeneration) return; // collectLatest : traitement annulé
                FirebaseUser u = repo.getCurrentUser();
                setOnMain(emailVerified, u != null && u.isEmailVerified());
            });
        } else {
            setOnMain(emailVerified, false);
        }
    }

    private static <T> void setOnMain(MutableLiveData<T> d, T v) {
        d.setValue(v);
    }

    public LiveData<Boolean> isLoading() { return loading; }
    public LiveData<String> getError() { return error; }
    public LiveData<String> getInfo() { return info; }
    public LiveData<Map<String, String>> getFieldErrors() { return fieldErrors; }
    public LiveData<String> getUid() { return uid; }
    public LiveData<Boolean> isEmailVerified() { return emailVerified; }

    /** Équivalent de {@code val loggedIn: Boolean get() = uid != null} (valeur instantanée). */
    public boolean isLoggedIn() { return uid.getValue() != null; }

    public void login(String email, String password) {
        if (!validate(AuthValidator.validateLogin(email, password))) return;
        submit(null, () -> repo.loginTask(email, password));
    }

    public void register(String nom, String prenom, String email, String password, String confirm, String filiere) {
        if (!validate(AuthValidator.validateRegister(nom, prenom, email, password, confirm, filiere))) return;
        submit(null, () -> repo.registerTask(nom, prenom, email, password, filiere));
    }

    public void sendPasswordReset(String email) {
        if (!validate(AuthValidator.validateReset(email))) return;
        submit("Si un compte existe pour cette adresse, un email de réinitialisation vient d'être envoyé.",
                () -> repo.sendPasswordResetTask(email));
    }

    public void resendVerification() {
        submit("Email de vérification envoyé. Pense à regarder tes courriers indésirables.",
                () -> repo.sendEmailVerificationTask());
    }

    public void refreshVerification() {
        submit(null, () -> TaskUtils.map(repo.reloadUserTask(), verified -> {
            emailVerified.setValue(verified);
            if (!verified) info.setValue("Email pas encore vérifié.");
            return (Void) null;
        }));
    }

    public void logout() {
        // retire le token FCM puis ferme la session ; l'échec est ignoré (runCatching)
        try {
            repo.logoutTask();
        } catch (RuntimeException ignored) { }
        uid.setValue(null); // l'écouteur confirmera ; on ferme l'accès aux écrans privés immédiatement
    }

    public void clearMessages() {
        error.setValue(null);
        info.setValue(null);
        fieldErrors.setValue(Collections.<String, String>emptyMap());
    }

    private boolean validate(Map<String, String> errors) {
        fieldErrors.setValue(errors);
        error.setValue(null);
        info.setValue(null);
        return errors.isEmpty();
    }

    private void submit(String success, Callable<Task<?>> block) {
        if (Boolean.TRUE.equals(loading.getValue())) return;
        loading.setValue(true);
        error.setValue(null);
        Task<?> task;
        try {
            task = block.call();
        } catch (Exception e) {
            error.setValue(FirebaseErrors.toFrenchMessage(e));
            loading.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    if (success != null) info.setValue(success);
                } else {
                    Exception e = t.getException();
                    if (e != null) error.setValue(FirebaseErrors.toFrenchMessage(e));
                }
            } finally {
                loading.setValue(false);
            }
        });
    }

    @Override
    protected void onCleared() {
        try { authRegistration.remove(); } catch (RuntimeException ignored) { }
    }
}
