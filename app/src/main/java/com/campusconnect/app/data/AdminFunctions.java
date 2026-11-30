package com.campusconnect.app.data;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Appel d'une fonction admin : le serveur vérifie le rôle ; ici on ne fait que transmettre et traduire les erreurs. */
public final class AdminFunctions {
    private AdminFunctions() {}

    public static Task<Map<String, Object>> callAdmin(FirebaseFunctions functions, String name) {
        return callAdmin(functions, name, Collections.<String, Object>emptyMap());
    }

    @SuppressWarnings("unchecked")
    public static Task<Map<String, Object>> callAdmin(FirebaseFunctions functions, String name, Map<String, Object> data) {
        return functions.getHttpsCallable(name).call(data).continueWithTask(t -> {
            if (t.isSuccessful()) {
                Object d = t.getResult().getData();
                Map<String, Object> m = d instanceof Map ? (Map<String, Object>) d : Collections.<String, Object>emptyMap();
                return Tasks.forResult(m);
            }
            Exception e = t.getException();
            if (e instanceof FirebaseFunctionsException) {
                FirebaseFunctionsException fe = (FirebaseFunctionsException) e;
                String msg;
                switch (fe.getCode()) {
                    case PERMISSION_DENIED: msg = "Action réservée aux administrateurs."; break;
                    case UNAUTHENTICATED: msg = "Session expirée : reconnecte-toi."; break;
                    case UNAVAILABLE:
                    case DEADLINE_EXCEEDED: msg = "Connexion impossible : vérifie ton réseau."; break;
                    default:
                        String m = fe.getMessage() == null ? "" : fe.getMessage();
                        msg = Texts.isBlank(m) ? "Opération impossible." : m;
                }
                return Tasks.<Map<String, Object>>forException(new AdminCallException(fe.getCode().name(), msg));
            }
            return TaskUtils.<Map<String, Object>>failed(t);
        });
    }

    /** Suppression d'un contenu géré par un admin, via la fonction journalisée (les règles interdisent la suppression directe). */
    public static Task<Void> deleteContent(String collection, String id) {
        Map<String, Object> data = new HashMap<>();
        data.put("collection", collection);
        data.put("id", id);
        return TaskUtils.done(callAdmin(FirebaseFunctions.getInstance(), "adminDeleteContent", data));
    }
}
