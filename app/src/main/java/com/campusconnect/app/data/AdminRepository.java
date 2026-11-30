package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.functions.FirebaseFunctions;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminRepository {
    private final FirebaseFirestore db;
    private final FirebaseFunctions functions;

    public AdminRepository() {
        this(FirebaseFirestore.getInstance(), FirebaseFunctions.getInstance());
    }

    public AdminRepository(FirebaseFirestore db, FirebaseFunctions functions) {
        this.db = db;
        this.functions = functions;
    }

    private static SimpleDateFormat dayFmt() {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE);
    }

    private static long ms(DocumentSnapshot d, String f) {
        Timestamp t = d.getTimestamp(f);
        return t != null ? t.toDate().getTime() : 0L;
    }

    private static String s(DocumentSnapshot d, String f) {
        String v = d.getString(f);
        return v != null ? v : "";
    }

    private static String str(@Nullable Object o) {
        return String.valueOf(o);
    }

    public Task<Dashboard> dashboardTask() {
        return TaskUtils.map(AdminFunctions.callAdmin(functions, "adminDashboard"), r -> AdminParser.dashboard(r));
    }

    public Task<UsersPage> listUsersTask(String search, @Nullable String after) {
        return listUsersTask(search, after, 20);
    }

    public Task<UsersPage> listUsersTask(String search, @Nullable String after, int pageSize) {
        Map<String, Object> data = new HashMap<>();
        data.put("search", search);
        data.put("after", after);
        data.put("pageSize", pageSize);
        return TaskUtils.map(AdminFunctions.callAdmin(functions, "adminListUsers", data), r -> {
            List<AdminUser> users = new ArrayList<>();
            Object raw = r.get("users");
            if (raw instanceof List) {
                for (Object o : (List<?>) raw) {
                    if (!(o instanceof Map)) continue;
                    Map<?, ?> m = (Map<?, ?>) o;
                    Object role = m.get("role");
                    users.add(new AdminUser(str(m.get("uid")), str(m.get("name")), str(m.get("email")),
                            Role.from(role instanceof String ? (String) role : null), str(m.get("filiere"))));
                }
            }
            Object next = r.get("next");
            return new UsersPage(users, next instanceof String ? (String) next : null);
        });
    }

    public Task<Void> setRoleTask(String uid, Role role) {
        Map<String, Object> data = new HashMap<>();
        data.put("uid", uid);
        data.put("role", role.name());
        return TaskUtils.done(AdminFunctions.callAdmin(functions, "setUserRole", data));
    }

    public Task<Void> deleteTask(String collection, String id) {
        return AdminFunctions.deleteContent(collection, id);
    }

    public Task<Void> saveTask(String kind, @Nullable String id, Map<String, Object> data) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("kind", kind);
        payload.put("id", id);
        payload.put("data", data);
        return TaskUtils.done(AdminFunctions.callAdmin(functions, "adminSaveContent", payload));
    }

    public Task<RideOverview> rideOverviewTask(String rideId) {
        Map<String, Object> data = new HashMap<>();
        data.put("rideId", rideId);
        return TaskUtils.map(AdminFunctions.callAdmin(functions, "adminRideOverview", data), r -> {
            Object rideRaw = r.get("ride");
            Map<?, ?> ride = rideRaw instanceof Map ? (Map<?, ?>) rideRaw : null;
            List<Tuple3<String, String, Long>> reqs = new ArrayList<>();
            Object rawReqs = r.get("requests");
            if (rawReqs instanceof List) {
                for (Object o : (List<?>) rawReqs) {
                    if (!(o instanceof Map)) continue;
                    Map<?, ?> m = (Map<?, ?>) o;
                    Object created = m.get("createdAt");
                    reqs.add(new Tuple3<>(str(m.get("passengerName")), str(m.get("status")),
                            created instanceof Number ? Long.valueOf(((Number) created).longValue()) : null));
                }
            }
            return new RideOverview(str(ride == null ? null : ride.get("fromCity")) + " → " + str(ride == null ? null : ride.get("toCity")),
                    str(ride == null ? null : ride.get("status")), reqs);
        });
    }

    public Task<Attendance> eventAttendanceTask(String eventId) {
        Map<String, Object> data = new HashMap<>();
        data.put("eventId", eventId);
        return TaskUtils.map(AdminFunctions.callAdmin(functions, "adminEventAttendance", data), r -> {
            Object rate = r.get("rate");
            Object partial = r.get("partial");
            return new Attendance(num(r, "registered"), num(r, "attended"), num(r, "cancelled"),
                    rate instanceof Number ? Double.valueOf(((Number) rate).doubleValue()) : null,
                    partial instanceof Boolean ? (Boolean) partial : false);
        });
    }

    private static long num(Map<String, Object> r, String k) {
        Object v = r.get(k);
        return v instanceof Number ? ((Number) v).longValue() : 0L;
    }

    public Task<AuditPage> auditPageTask(@Nullable Timestamp cursor) {
        return auditPageTask(cursor, 25L);
    }

    /** Journal : lecture directe (règles : admins seulement), du plus récent au plus ancien, 25 par page. */
    @SuppressWarnings("unchecked")
    public Task<AuditPage> auditPageTask(@Nullable Timestamp cursor, final long size) {
        Query q = db.collection("adminAuditLogs").orderBy("at", Query.Direction.DESCENDING);
        if (cursor != null) q = q.startAfter(cursor);
        return TaskUtils.map(q.limit(size).get(), snapshot -> {
            List<DocumentSnapshot> docs = snapshot.getDocuments();
            List<AuditEntry> entries = new ArrayList<>();
            for (DocumentSnapshot d : docs) {
                Object details = d.get("details");
                entries.add(new AuditEntry(d.getId(), ms(d, "at"), s(d, "actorUid"), s(d, "action"), s(d, "targetType"), s(d, "targetId"),
                        details instanceof Map ? (Map<String, Object>) details : Collections.<String, Object>emptyMap()));
            }
            Timestamp last = docs.isEmpty() ? null : docs.get(docs.size() - 1).getTimestamp("at");
            return new AuditPage(entries, last, docs.size() == size);
        });
    }

    /** Lignes génériques (titre / détail / badge) d'une collection suivie en direct. */
    public ListenerRegistration listenRows(final AdminSection section, final Listener<List<AdminRow>> listener) {
        String col = section.getCollection();
        if (col == null) {
            listener.onValue(Collections.<AdminRow>emptyList());
            listener.onComplete();
            return QueryListeners.noop();
        }
        return db.collection(col).limit(500).addSnapshotListener((snap, error) -> {
            if (error != null) {
                listener.onError(error);
                return;
            }
            List<AdminRow> rows = new ArrayList<>();
            if (snap != null) for (DocumentSnapshot d : snap.getDocuments()) rows.add(toRow(section, d));
            listener.onValue(rows);
        });
    }

    public ListenerRegistration listenContentRows(final String kind, final Listener<List<AdminRow>> listener) {
        String col;
        switch (kind) {
            case "faq": col = "faq"; break;
            case "adminService": col = "adminServices"; break;
            default: col = "faqCategories";
        }
        return db.collection(col).limit(500).addSnapshotListener((snap, error) -> {
            if (error != null) {
                listener.onError(error);
                return;
            }
            List<AdminRow> rows = new ArrayList<>();
            if (snap != null) {
                for (DocumentSnapshot d : snap.getDocuments()) {
                    switch (kind) {
                        case "faq":
                            rows.add(new AdminRow(d.getId(), s(d, "question"), Texts.take(s(d, "answer"), 80), s(d, "topic"), ms(d, "updatedAt")));
                            break;
                        case "adminService":
                            rows.add(new AdminRow(d.getId(), s(d, "name"), s(d, "hours"), "", ms(d, "updatedAt")));
                            break;
                        default:
                            Long order = d.getLong("order");
                            rows.add(new AdminRow(d.getId(), s(d, "name"), "ordre " + (order != null ? order : 0L), "", ms(d, "updatedAt")));
                    }
                }
            }
            listener.onValue(rows);
        });
    }

    private static AdminRow toRow(AdminSection section, DocumentSnapshot d) {
        SimpleDateFormat fmt = dayFmt();
        switch (section) {
            case ANNOUNCEMENTS: {
                String cat = s(d, "category");
                return new AdminRow(d.getId(), s(d, "title"), s(d, "priority") + " · " + fmt.format(new Date(ms(d, "createdAt"))),
                        Texts.isBlank(cat) ? "GENERAL" : cat, ms(d, "createdAt"));
            }
            case EVENTS: {
                long start = ms(d, "date");
                boolean upcoming = start >= System.currentTimeMillis();
                Long reg = d.getLong("registeredCount");
                return new AdminRow(d.getId(), s(d, "title"), fmt.format(new Date(start)) + " · " + (reg != null ? reg : 0L) + " inscrit(s)",
                        upcoming ? "À venir" : "Passé", start);
            }
            case COURSES:
                return new AdminRow(d.getId(), s(d, "course"),
                        Texts.trim(s(d, "day") + " " + s(d, "start") + "-" + s(d, "end") + " · " + s(d, "group")), s(d, "day"), 0L);
            case EXAMS:
                return new AdminRow(d.getId(), s(d, "course"),
                        Texts.trim(s(d, "date") + " " + s(d, "start") + " · " + s(d, "room")), "", ms(d, "createdAt"));
            case RIDES: {
                Long pending = d.getLong("pendingCount");
                return new AdminRow(d.getId(), s(d, "fromCity") + " → " + s(d, "toCity"),
                        fmt.format(new Date(ms(d, "departureAt"))) + " · " + (pending != null ? pending : 0L) + " demande(s) en attente",
                        s(d, "status"), ms(d, "departureAt"));
            }
            default:
                return new AdminRow(d.getId(), d.getId(), "", "", 0L);
        }
    }
}
