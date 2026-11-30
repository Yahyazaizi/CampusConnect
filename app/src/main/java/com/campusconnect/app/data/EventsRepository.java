package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Accès aux événements.
 * - Lecture : Firestore (temps réel).
 * - Inscription, annulation, QR et pointage : UNIQUEMENT via Cloud Functions (functions/events.js) ; le client n'écrit
 *   jamais une inscription, un jeton ou une présence (voir firestore.rules).
 * - Création d'événement : écriture Firestore directe, validée par les règles (admin, organisateur = soi-même).
 */
public class EventsRepository {
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;
    private final FirebaseFunctions functions;

    public EventsRepository() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance(), FirebaseFunctions.getInstance());
    }

    public EventsRepository(FirebaseFirestore db, FirebaseAuth auth, FirebaseFunctions functions) {
        this.db = db;
        this.auth = auth;
        this.functions = functions;
    }

    private String uid() {
        FirebaseUser u = auth.getCurrentUser();
        return u == null || u.getUid() == null ? "" : u.getUid();
    }

    private String organizerName() {
        FirebaseUser u = auth.getCurrentUser();
        String display = u == null ? null : u.getDisplayName();
        String name;
        if (display != null && Texts.isNotBlank(display)) {
            name = display;
        } else {
            String email = u == null ? null : u.getEmail();
            if (email == null) name = "";
            else {
                int at = email.indexOf('@');
                name = at < 0 ? email : email.substring(0, at);
            }
        }
        return Texts.take(name, 80);
    }

    public String currentUid() {
        return uid();
    }

    // --- Lecture temps réel ---

    public ListenerRegistration listenEvents(Listener<List<Event>> listener) {
        return QueryListeners.listenObjects(db.collection("events").orderBy("date"), Event.class, listener);
    }

    /** Historique personnel (inscriptions, annulations, présences). */
    public ListenerRegistration listenMyRegistrations(Listener<List<EventRegistration>> listener) {
        String id = uid();
        if (id.isEmpty()) {
            listener.onComplete();
            return QueryListeners.noop();
        }
        return QueryListeners.listenObjects(
                db.collection("users").document(id).collection("eventRegistrations"), EventRegistration.class, listener);
    }

    /** Participants d'un événement (lecture réservée aux administrateurs par les règles). */
    public ListenerRegistration listenParticipants(String eventId, Listener<List<EventParticipant>> listener) {
        return QueryListeners.listenObjects(
                db.collection("events").document(eventId).collection("registrations").orderBy("registeredAt"),
                EventParticipant.class, listener);
    }

    // --- Actions serveur ---

    public Task<Void> registerTask(String eventId) {
        return TaskUtils.done(call("registerForEvent", eventArgs(eventId)));
    }

    public Task<Void> cancelRegistrationTask(String eventId) {
        return TaskUtils.done(call("cancelEventRegistration", eventArgs(eventId)));
    }

    /** Demande un nouveau jeton de QR code (l'ancien est révoqué par le serveur). */
    public Task<QrTicket> issueQrTask(String eventId) {
        return call("issueEventQrToken", eventArgs(eventId)).continueWithTask(t -> {
            if (!t.isSuccessful()) return TaskUtils.<QrTicket>failed(t);
            Map<String, Object> r = t.getResult();
            Object token = r.get("token");
            if (!(token instanceof String)) {
                return Tasks.<QrTicket>forException(new EventCallException(null, "Réponse invalide du serveur."));
            }
            return Tasks.forResult(new QrTicket((String) token, longOrZero(r.get("expiresAtMillis"))));
        });
    }

    /** Pointage (organisateur) : le serveur vérifie tout ; le contenu du QR n'est jamais cru sur parole. */
    public Task<CheckInResult> checkInTask(String eventId, String token) {
        Map<String, Object> args = eventArgs(eventId);
        args.put("token", token);
        return TaskUtils.map(call("checkInAttendee", args), (Map<String, Object> r) -> {
            Object name = r.get("attendeeName");
            return new CheckInResult(name instanceof String ? (String) name : "Participant", longOrZero(r.get("scannedAtMillis")));
        });
    }

    private static long longOrZero(@Nullable Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    private static Map<String, Object> eventArgs(String eventId) {
        Map<String, Object> args = new HashMap<>();
        args.put("eventId", eventId);
        return args;
    }

    @SuppressWarnings("unchecked")
    private Task<Map<String, Object>> call(String name, Map<String, Object> args) {
        return functions.getHttpsCallable(name).call(args).continueWithTask(t -> {
            if (t.isSuccessful()) {
                Object data = t.getResult().getData();
                return Tasks.forResult(data instanceof Map ? (Map<String, Object>) data : Collections.<String, Object>emptyMap());
            }
            Exception e = t.getException();
            if (e instanceof FirebaseFunctionsException) {
                FirebaseFunctionsException fe = (FirebaseFunctionsException) e;
                return Tasks.<Map<String, Object>>forException(
                        new EventCallException(fe.getCode().name(), fe.getMessage() != null ? fe.getMessage() : ""));
            }
            return TaskUtils.<Map<String, Object>>failed(t);
        });
    }

    // --- Administration ---

    /** Les règles exigent : admin (claim), organizerId = soi, createdAt = heure serveur, registeredCount = 0, date future. */
    public Task<Void> createEventTask(EventDraft draft) {
        Map<String, Object> data = new HashMap<>();
        data.put("title", draft.getTitle());
        data.put("description", draft.getDescription());
        data.put("location", draft.getLocation());
        data.put("date", new Timestamp(new Date(draft.getStartMillis())));
        data.put("endsAt", new Timestamp(new Date(draft.getEndMillis())));
        data.put("capacity", draft.getCapacity());
        data.put("organizerId", uid());
        data.put("organizerName", organizerName());
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("registeredCount", 0);
        return TaskUtils.done(db.collection("events").add(data));
    }
}
