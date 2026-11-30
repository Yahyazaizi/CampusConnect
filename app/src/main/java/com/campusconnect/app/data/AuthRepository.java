package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.messaging.FirebaseMessaging;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;

public class AuthRepository {
    private static final Object LOCK = new Object();
    /** Fin de la dernière opération protégée : remplace le Mutex Kotlin (profileLock), non réentrant comme lui. */
    private static Task<Void> lockTail = Tasks.forResult(null);

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    public AuthRepository() {
        this(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance());
    }

    public AuthRepository(FirebaseAuth auth, FirebaseFirestore db) {
        this.auth = auth;
        this.db = db;
    }

    /** Exécute {@code body} quand toutes les opérations précédentes protégées par le verrou sont terminées. */
    private static <T> Task<T> withProfileLock(final Callable<Task<T>> body) {
        synchronized (LOCK) {
            Task<T> result = lockTail.continueWithTask(previous -> {
                try {
                    return body.call();
                } catch (Exception e) {
                    return Tasks.<T>forException(e);
                }
            });
            lockTail = TaskUtils.ignoreFailure(result);
            return result;
        }
    }

    @Nullable
    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }

    /**
     * UID de l'utilisateur connecté (null = déconnecté). Réagit aux connexions, déconnexions et révocations.
     * Les valeurs identiques consécutives sont ignorées (distinctUntilChanged).
     */
    public ListenerRegistration listenAuthState(final Listener<String> listener) {
        final Object[] last = new Object[] { null };
        final boolean[] first = new boolean[] { true };
        final FirebaseAuth.AuthStateListener authListener = a -> {
            FirebaseUser u = a.getCurrentUser();
            String uid = u == null ? null : u.getUid();
            synchronized (last) {
                if (!first[0] && java.util.Objects.equals(last[0], uid)) return;
                first[0] = false;
                last[0] = uid;
            }
            listener.onValue(uid);
        };
        auth.addAuthStateListener(authListener);
        return () -> auth.removeAuthStateListener(authListener);
    }

    public Task<Void> loginTask(String email, String password) {
        return TaskUtils.done(auth.signInWithEmailAndPassword(Texts.trim(email).toLowerCase(Locale.ROOT), password));
    }

    public Task<Void> registerTask(final String nom, final String prenom, final String email, final String password, final String filiere) {
        // Le verrou empêche ensureProfile() (déclenché par l'écouteur d'authentification)
        // de créer le profil en même temps que nous.
        return withProfileLock(() -> {
            final String mail = Texts.trim(email).toLowerCase(Locale.ROOT);
            return auth.createUserWithEmailAndPassword(mail, password).continueWithTask(created -> {
                if (!created.isSuccessful()) return TaskUtils.<Void>failed(created);
                final FirebaseUser user = created.getResult().getUser();
                if (user == null) return Tasks.<Void>forException(new IllegalStateException("Création du compte impossible"));
                final String n = Texts.trim(nom);
                final String p = Texts.trim(prenom);
                final String full = p + " " + n;
                return TaskUtils.ignoreFailure(user.getIdToken(true))
                        .continueWithTask(x -> TaskUtils.ignoreFailure(user.updateProfile(
                                new UserProfileChangeRequest.Builder().setDisplayName(full).build())))
                        // Si cette écriture échoue (hors ligne), ensureProfile() recréera le profil à la prochaine ouverture.
                        .continueWithTask(x -> TaskUtils.ignoreFailure(db.collection("users").document(user.getUid()).set(
                                newProfile(user.getUid(), full, n, p, mail, Texts.trim(filiere)))))
                        .continueWithTask(x -> TaskUtils.ignoreFailure(user.sendEmailVerification()));
            });
        });
    }

    private static UserProfile newProfile(String uid, String full, String nom, String prenom, String mail, String filiere) {
        UserProfile profile = new UserProfile();
        profile.setUid(uid);
        profile.setName(full);
        profile.setNom(nom);
        profile.setPrenom(prenom);
        profile.setEmail(mail);
        profile.setFiliere(filiere);
        profile.setRole(Role.ETUDIANT.name());   // refusé par les règles si autre chose
        profile.setCreatedAt(Timestamp.now());
        return profile;
    }

    public Task<Void> sendPasswordResetTask(String email) {
        return auth.sendPasswordResetEmail(Texts.trim(email).toLowerCase(Locale.ROOT)).continueWithTask(t -> {
            if (t.isSuccessful()) return Tasks.<Void>forResult(null);
            // On ne révèle pas si un compte existe pour cette adresse.
            if (t.getException() instanceof FirebaseAuthInvalidUserException) return Tasks.<Void>forResult(null);
            return TaskUtils.<Void>failed(t);
        });
    }

    public Task<Void> sendEmailVerificationTask() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? Tasks.<Void>forResult(null) : user.sendEmailVerification();
    }

    /** Recharge l'utilisateur depuis le serveur et renvoie true si l'email est vérifié. */
    public Task<Boolean> reloadUserTask() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return Tasks.forResult(false);
        return user.reload().continueWithTask(t -> {
            if (!t.isSuccessful()) return TaskUtils.<Boolean>failed(t);
            FirebaseUser now = auth.getCurrentUser();
            return Tasks.forResult(now != null && now.isEmailVerified());
        });
    }

    /**
     * Rôle lu dans le Custom Claim `role` du jeton (posé côté serveur uniquement).
     * Ne lit JAMAIS le champ `role` de Firestore pour décider d'une autorisation.
     */
    public Task<Role> roleFromClaimsTask(boolean forceRefresh) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return Tasks.forResult(Role.ETUDIANT);
        return user.getIdToken(forceRefresh).continueWithTask(t -> {
            if (!t.isSuccessful()) return TaskUtils.<Role>failed(t);
            Object claim = t.getResult().getClaims().get("role");
            return Tasks.forResult(Role.from(claim instanceof String ? (String) claim : null));
        });
    }

    /** À appeler quand une session démarre (connexion ou reprise au lancement). Ne lève jamais d'erreur. */
    public Task<Void> onSessionStartedTask() {
        return validateSession().continueWithTask(v -> {
            if (auth.getCurrentUser() == null) return Tasks.<Void>forResult(null);
            return TaskUtils.ignoreFailure(ensureProfileTask()).continueWithTask(x -> refreshToken());
        });
    }

    /** Déconnecte si le compte a été supprimé/désactivé ; conserve la session si on est simplement hors ligne. */
    private Task<Void> validateSession() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return Tasks.forResult(null);
        return user.reload().continueWithTask(t -> {
            if (!t.isSuccessful() && t.getException() instanceof FirebaseAuthInvalidUserException) {
                auth.signOut();
            }
            // hors ligne ou erreur temporaire : on garde la session
            return Tasks.<Void>forResult(null);
        });
    }

    /**
     * Crée le profil s'il manque et complète les anciens profils (migration sans perte, voir ProfileMigration).
     * Idempotent : ne fait rien si le profil est déjà complet.
     */
    public Task<Void> ensureProfileTask() {
        return withProfileLock(() -> {
            final FirebaseUser user = auth.getCurrentUser();
            if (user == null) return Tasks.<Void>forResult(null);
            final DocumentReference ref = db.collection("users").document(user.getUid());
            return ref.get().continueWithTask(t -> {
                if (!t.isSuccessful()) return TaskUtils.<Void>failed(t);
                com.google.firebase.firestore.DocumentSnapshot snap = t.getResult();
                Map<String, Object> data = snap.exists() ? snap.getData() : null;
                Map<String, Object> existing = data != null ? data : Collections.<String, Object>emptyMap();
                String email = user.getEmail() != null ? user.getEmail() : "";
                String displayName = user.getDisplayName() != null ? user.getDisplayName() : "";
                Long creationMillis = user.getMetadata() != null ? Long.valueOf(user.getMetadata().getCreationTimestamp()) : null;
                Map<String, Object> patch = ProfileMigration.patchFor(existing, user.getUid(), email, displayName, creationMillis);
                if (patch.isEmpty()) return Tasks.<Void>forResult(null);
                return snap.exists() ? ref.update(patch) : ref.set(patch);
            });
        });
    }

    /** Enregistre le token FCM. Un échec ici ne doit pas bloquer la session. */
    private Task<Void> refreshToken() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return Tasks.forResult(null);
        final String uid = user.getUid();
        Task<Void> chain = FirebaseMessaging.getInstance().getToken().continueWithTask(t -> {
            if (!t.isSuccessful()) return TaskUtils.<Void>failed(t);
            return db.collection("users").document(uid).update("fcmToken", t.getResult())
                    .continueWithTask(u -> {
                        if (!u.isSuccessful()) return TaskUtils.<Void>failed(u);
                        return FirebaseMessaging.getInstance().subscribeToTopic("announcements");
                    });
        });
        return TaskUtils.ignoreFailure(chain);
    }

    /**
     * Déconnexion. SÉCURITÉ : le token FCM est retiré du profil et invalidé AVANT la fermeture de session, sinon les
     * notifications de messages privés du compte précédent continueraient d'arriver sur cet appareil (compte suivant).
     * Chaque étape a un délai maximal (hors ligne, une écriture Firestore reste en attente) et n'empêche jamais la déconnexion.
     */
    public Task<Void> logoutTask() {
        FirebaseUser user = auth.getCurrentUser();
        final String uid = user == null ? null : user.getUid();
        Task<Void> step1 = TaskUtils.ignoreFailureWithTimeout(FirebaseMessaging.getInstance().unsubscribeFromTopic("announcements"), 3_000);
        Task<Void> step2 = step1.continueWithTask(x -> uid == null
                ? Tasks.<Void>forResult(null)
                : TaskUtils.ignoreFailureWithTimeout(db.collection("users").document(uid).update("fcmToken", FieldValue.delete()), 3_000));
        Task<Void> step3 = step2.continueWithTask(x ->
                TaskUtils.ignoreFailureWithTimeout(FirebaseMessaging.getInstance().deleteToken(), 3_000));
        return step3.continueWithTask(x -> {
            auth.signOut();
            return Tasks.<Void>forResult(null);
        });
    }
}
