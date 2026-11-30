package com.campusconnect.app.data;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.functions.FirebaseFunctions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CampusRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseFunctions functions = FirebaseFunctions.getInstance();

    private String uid() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        return u == null || u.getUid() == null ? "" : u.getUid();
    }

    private String userName() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u != null && u.getDisplayName() != null && Texts.isNotBlank(u.getDisplayName())) return u.getDisplayName();
        String email = u == null ? null : u.getEmail();
        if (email == null) return "";
        int at = email.indexOf('@');
        return at < 0 ? email : email.substring(0, at);
    }

    public ListenerRegistration listenAnnouncements(Listener<List<Announcement>> l) {
        return QueryListeners.listenObjects(db.collection("announcements").orderBy("createdAt", Query.Direction.DESCENDING), Announcement.class, l);
    }

    public ListenerRegistration listenSchedule(Listener<List<ScheduleItem>> l) {
        return QueryListeners.listenObjects(db.collection("schedule").orderBy("start"), ScheduleItem.class, l);
    }

    public ListenerRegistration listenRides(Listener<List<Ride>> l) {
        return QueryListeners.listenObjects(db.collection("rides"), Ride.class, l);
    }

    public ListenerRegistration listenMessages(String roomId, Listener<List<ChatMessage>> l) {
        return QueryListeners.listenObjects(
                db.collection("rooms").document(roomId).collection("messages").orderBy("createdAt").limitToLast(100),
                ChatMessage.class, l);
    }

    public Task<List<FaqItem>> faqTask() {
        return TaskUtils.map(db.collection("faq").get(), snapshot -> snapshot.toObjects(FaqItem.class));
    }

    public Task<?> createRideTask(String fromCity, String toCity, long departureAtMillis, int seats) {
        Map<String, Object> data = new HashMap<>();
        data.put("fromCity", Texts.trim(fromCity));
        data.put("toCity", Texts.trim(toCity));
        data.put("departureAtMillis", departureAtMillis);
        data.put("seats", seats);
        return functions.getHttpsCallable("publishRide").call(data);
    }

    public Task<?> joinRideTask(String rideId) {
        Map<String, Object> data = new HashMap<>();
        data.put("rideId", rideId);
        data.put("seats", 1);
        data.put("message", "");
        return functions.getHttpsCallable("requestRide").call(data);
    }

    public Task<?> sendMessageTask(String roomId, String text) {
        ChatMessage m = new ChatMessage();
        m.setSenderId(uid());
        m.setSenderName(userName());
        m.setText(Texts.trim(text));
        return db.collection("rooms").document(roomId).collection("messages").add(m);
    }

    public String currentUid() {
        return uid();
    }
}
