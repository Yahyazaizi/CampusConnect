package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.CheckInResult;
import com.campusconnect.app.data.Event;
import com.campusconnect.app.data.EventCallException;
import com.campusconnect.app.data.EventDraft;
import com.campusconnect.app.data.EventFormResult;
import com.campusconnect.app.data.EventMessages;
import com.campusconnect.app.data.EventParticipant;
import com.campusconnect.app.data.EventRegistration;
import com.campusconnect.app.data.EventValidator;
import com.campusconnect.app.data.EventsRepository;
import com.campusconnect.app.data.Listener;
import com.campusconnect.app.data.QrPayload;
import com.campusconnect.app.data.QrTicket;
import com.campusconnect.app.data.ScanFeedback;
import com.campusconnect.app.data.ScanFeedbacks;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

public class EventsViewModel extends ViewModel {
    static final long REPEAT_WINDOW_MS = 4_000L;

    private final EventsRepository repo;

    // --- Données ---
    private final MutableLiveData<List<Event>> events = new MutableLiveData<>(Collections.<Event>emptyList());
    private final MutableLiveData<Map<String, EventRegistration>> registrations =
            new MutableLiveData<>(Collections.<String, EventRegistration>emptyMap());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(true);
    private final MutableLiveData<String> error = new MutableLiveData<>(null);

    // --- Actions de l'étudiant ---
    private final MutableLiveData<String> busyEventId = new MutableLiveData<>(null);
    private final MutableLiveData<String> message = new MutableLiveData<>(null);
    private final MutableLiveData<QrState> qr = new MutableLiveData<QrState>(QrState.Idle.INSTANCE);

    // --- Participants (organisateur / admin) ---
    private final MutableLiveData<List<EventParticipant>> participants =
            new MutableLiveData<>(Collections.<EventParticipant>emptyList());
    private final MutableLiveData<Boolean> participantsLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> participantsError = new MutableLiveData<>(null);

    // --- Scanner ---
    private final MutableLiveData<ScanFeedback> scanFeedback = new MutableLiveData<>(null);
    /** Change à chaque retour visuel : relance minuteur et vibration même si deux messages sont identiques. */
    private final MutableLiveData<Integer> scanSeq = new MutableLiveData<>(0);
    private final MutableLiveData<Boolean> scanBusy = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> scannedCount = new MutableLiveData<>(0);

    // --- Création (admin) ---
    private final MutableLiveData<Boolean> creating = new MutableLiveData<>(false);
    private final MutableLiveData<Map<String, String>> createErrors = new MutableLiveData<>(Collections.<String, String>emptyMap());
    private final MutableLiveData<String> createError = new MutableLiveData<>(null);

    private ListenerRegistration eventsRegistration;
    private ListenerRegistration registrationsRegistration;
    private ListenerRegistration participantsRegistration;
    private int startGeneration = 0;
    private int participantsGeneration = 0;
    private String lastRaw = null;
    private long lastRawAt = 0L;

    public EventsViewModel() {
        this(new EventsRepository());
    }

    public EventsViewModel(EventsRepository repo) {
        this.repo = repo;
        start();
    }

    public String getUid() { return repo.currentUid(); }

    public LiveData<List<Event>> getEvents() { return events; }
    public LiveData<Map<String, EventRegistration>> getRegistrations() { return registrations; }
    public LiveData<Boolean> isLoading() { return loading; }
    public LiveData<String> getError() { return error; }
    public LiveData<String> getBusyEventId() { return busyEventId; }
    public LiveData<String> getMessage() { return message; }
    public LiveData<QrState> getQr() { return qr; }
    public LiveData<List<EventParticipant>> getParticipants() { return participants; }
    public LiveData<Boolean> isParticipantsLoading() { return participantsLoading; }
    public LiveData<String> getParticipantsError() { return participantsError; }
    public LiveData<ScanFeedback> getScanFeedback() { return scanFeedback; }
    public LiveData<Integer> getScanSeq() { return scanSeq; }
    public LiveData<Boolean> isScanBusy() { return scanBusy; }
    public LiveData<Integer> getScannedCount() { return scannedCount; }
    public LiveData<Boolean> isCreating() { return creating; }
    public LiveData<Map<String, String>> getCreateErrors() { return createErrors; }
    public LiveData<String> getCreateError() { return createError; }

    private static boolean on(LiveData<Boolean> d) { return Boolean.TRUE.equals(d.getValue()); }

    /** (Re)lance l'écoute des événements et de l'historique personnel. */
    public void start() {
        final int gen = ++startGeneration;
        removeRegistration(eventsRegistration);
        removeRegistration(registrationsRegistration);
        loading.setValue(true);
        error.setValue(null);
        eventsRegistration = repo.listenEvents(new Listener<List<Event>>() {
            @Override public void onValue(List<Event> value) {
                if (gen != startGeneration) return;
                events.setValue(value == null ? Collections.<Event>emptyList() : value);
                error.setValue(null);
                loading.setValue(false);
            }
            @Override public void onError(Exception e) {
                if (gen != startGeneration) return;
                error.setValue("Impossible de charger les événements.");
                loading.setValue(false);
            }
            @Override public void onComplete() { }
        });
        registrationsRegistration = repo.listenMyRegistrations(new Listener<List<EventRegistration>>() {
            @Override public void onValue(List<EventRegistration> list) {
                if (gen != startGeneration || list == null) return;
                Map<String, EventRegistration> byId = new LinkedHashMap<>();
                for (EventRegistration r : list) byId.put(r.getId(), r); // associateBy { it.id }
                registrations.setValue(byId);
            }
            @Override public void onError(Exception e) { /* l'historique est un plus : les événements restent utilisables */ }
            @Override public void onComplete() { }
        });
    }

    private static void removeRegistration(ListenerRegistration r) {
        if (r != null) {
            try { r.remove(); } catch (RuntimeException ignored) { }
        }
    }

    public void clearMessage() {
        message.setValue(null);
    }

    // ---------------------------------------------------------------------------------------------
    // Inscription / annulation (Cloud Functions : capacité et doublons vérifiés dans une transaction serveur)

    public void register(String eventId) {
        act(eventId, "Inscription confirmée ✅", () -> repo.registerTask(eventId));
    }

    public void cancelRegistration(String eventId) {
        act(eventId, "Inscription annulée.", () -> repo.cancelRegistrationTask(eventId));
    }

    private void act(String eventId, String success, Callable<Task<?>> block) {
        if (busyEventId.getValue() != null) return; // un seul appel à la fois : pas de double clic
        busyEventId.setValue(eventId);
        message.setValue(null);
        Task<?> task;
        try {
            task = block.call();
        } catch (Exception e) {
            message.setValue(actionMessage(e));
            busyEventId.setValue(null);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) message.setValue(success);
                else message.setValue(actionMessage(t.getException()));
            } finally {
                busyEventId.setValue(null);
            }
        });
    }

    private static String actionMessage(Throwable e) {
        if (e instanceof EventCallException) return EventMessages.eventActionMessage(((EventCallException) e).getCode(), e.getMessage());
        return "Une erreur est survenue. Réessaie.";
    }

    // ---------------------------------------------------------------------------------------------
    // QR code de l'étudiant

    public void loadQr(String eventId) {
        qr.setValue(QrState.Loading.INSTANCE);
        Task<QrTicket> task;
        try {
            task = repo.issueQrTask(eventId);
        } catch (RuntimeException e) {
            qr.setValue(qrFailure(e));
            return;
        }
        task.addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                try {
                    qr.setValue(new QrState.Ready(QrPayload.encode(t.getResult().getToken())));
                } catch (RuntimeException e) {
                    qr.setValue(qrFailure(e));
                }
            } else {
                qr.setValue(qrFailure(t.getException()));
            }
        });
    }

    private static QrState qrFailure(Throwable e) {
        if (e instanceof EventCallException) {
            return new QrState.Failed(EventMessages.eventActionMessage(((EventCallException) e).getCode(), e.getMessage()));
        }
        return new QrState.Failed("Impossible de générer le QR code. Réessaie.");
    }

    public void clearQr() {
        qr.setValue(QrState.Idle.INSTANCE);
    }

    // ---------------------------------------------------------------------------------------------
    // Participants

    public void observeParticipants(String eventId) {
        final int gen = ++participantsGeneration;
        removeRegistration(participantsRegistration);
        participants.setValue(Collections.<EventParticipant>emptyList());
        participantsLoading.setValue(true);
        participantsError.setValue(null);
        participantsRegistration = repo.listenParticipants(eventId, new Listener<List<EventParticipant>>() {
            @Override public void onValue(List<EventParticipant> value) {
                if (gen != participantsGeneration) return;
                participants.setValue(value == null ? Collections.<EventParticipant>emptyList() : value);
                participantsLoading.setValue(false);
            }
            @Override public void onError(Exception e) {
                if (gen != participantsGeneration) return;
                participantsError.setValue("Impossible de charger les participants (droits d'administrateur requis).");
                participantsLoading.setValue(false);
            }
            @Override public void onComplete() { }
        });
    }

    public void stopParticipants() {
        participantsGeneration++;
        removeRegistration(participantsRegistration);
        participantsRegistration = null;
    }

    // ---------------------------------------------------------------------------------------------
    // Scanner (organisateur)

    public void startScanSession() {
        scannedCount.setValue(0);
        scanFeedback.setValue(null);
        lastRaw = null;
    }

    public void dismissScanFeedback() {
        scanFeedback.setValue(null);
    }

    /**
     * Reçoit le texte d'un QR. Le contenu n'est jamais considéré comme une preuve : il est seulement vérifié
     * (format) puis envoyé au serveur, qui décide. Le jeton n'est ni affiché ni journalisé.
     */
    public void onScanned(String eventId, String raw) {
        if (on(scanBusy)) return;
        long now = System.currentTimeMillis();
        if (raw.equals(lastRaw) && now - lastRawAt < REPEAT_WINDOW_MS) return; // la caméra relit le même QR en boucle
        lastRaw = raw;
        lastRawAt = now;

        String token = QrPayload.parse(raw);
        if (token == null) {
            show(ScanFeedbacks.notAnEventQr());
            return;
        }
        scanBusy.setValue(true);
        Task<CheckInResult> task;
        try {
            task = repo.checkInTask(eventId, token);
        } catch (RuntimeException e) {
            show(scanError(e));
            scanBusy.setValue(false);
            lastRawAt = System.currentTimeMillis();
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    scannedCount.setValue(scannedCount.getValue() + 1);
                    show(ScanFeedbacks.success(t.getResult().getAttendeeName()));
                } else {
                    show(scanError(t.getException()));
                }
            } finally {
                scanBusy.setValue(false);
                lastRawAt = System.currentTimeMillis();
            }
        });
    }

    private static ScanFeedback scanError(Throwable e) {
        if (e instanceof EventCallException) return ScanFeedbacks.fromError(((EventCallException) e).getCode(), e.getMessage());
        return ScanFeedbacks.fromError(null, null);
    }

    private void show(ScanFeedback feedback) {
        scanFeedback.setValue(feedback);
        scanSeq.setValue(scanSeq.getValue() + 1);
    }

    // ---------------------------------------------------------------------------------------------
    // Création d'événement (admin ; les règles Firestore refusent tout autre compte)

    public void clearCreateState() {
        createErrors.setValue(Collections.<String, String>emptyMap());
        createError.setValue(null);
    }

    public void createEvent(String title, String description, String location,
                            String capacity, String date, String time, String durationMinutes,
                            Runnable onCreated) {
        if (on(creating)) return;
        createError.setValue(null);
        EventFormResult result = EventValidator.validate(
                title, description, location, capacity, date, time, durationMinutes, System.currentTimeMillis());
        createErrors.setValue(result.getErrors());
        EventDraft draft = result.getDraft();
        if (draft == null) return;
        creating.setValue(true);
        Task<Void> task;
        try {
            task = repo.createEventTask(draft);
        } catch (RuntimeException e) {
            createError.setValue(CREATE_REFUSED);
            creating.setValue(false);
            return;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    message.setValue("Événement créé ✅");
                    if (onCreated != null) onCreated.run();
                } else {
                    createError.setValue(CREATE_REFUSED);
                }
            } catch (RuntimeException e) {
                createError.setValue(CREATE_REFUSED);
            } finally {
                creating.setValue(false);
            }
        });
    }

    private static final String CREATE_REFUSED = "Création refusée. Vérifie ta connexion et tes droits d'administrateur.";

    @Override
    protected void onCleared() {
        startGeneration++;
        participantsGeneration++;
        removeRegistration(eventsRegistration);
        removeRegistration(registrationsRegistration);
        removeRegistration(participantsRegistration);
    }
}
