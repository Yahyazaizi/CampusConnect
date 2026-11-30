package com.campusconnect.app.data;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.List;

public class ScheduleRepository {
    private final FirebaseFirestore db;

    public ScheduleRepository() {
        this(FirebaseFirestore.getInstance());
    }

    public ScheduleRepository(FirebaseFirestore db) {
        this.db = db;
    }

    /**
     * Écoute une collection. Une erreur (réseau, droits) est PROPAGÉE pour que l'écran puisse afficher un état
     * d'erreur, et un document illisible n'invalide pas les autres.
     */
    private <T> ListenerRegistration collectionListener(String name, final Class<T> type, final Listener<Loaded<T>> listener) {
        return db.collection(name).addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                listener.onError(error);
                return;
            }
            int skipped = 0;
            List<T> items = new ArrayList<>();
            if (snapshot != null) {
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    T obj = null;
                    try {
                        obj = doc.toObject(type);
                    } catch (Exception ignored) {
                        // document illisible : ignoré et compté
                    }
                    if (obj == null) skipped++; else items.add(obj);
                }
            }
            listener.onValue(new Loaded<>(items, skipped));
        });
    }

    public ListenerRegistration listenCourses(Listener<Loaded<ScheduleItem>> listener) {
        return collectionListener("schedule", ScheduleItem.class, listener);
    }

    public ListenerRegistration listenExams(Listener<Loaded<ExamItem>> listener) {
        return collectionListener("exams", ExamItem.class, listener);
    }

    // --- Écriture : réservée aux administrateurs (firestore.rules refuse tout autre compte) ---

    public Task<?> saveCourseTask(ScheduleItem item) {
        CollectionReference col = db.collection("schedule");
        return Texts.isBlank(item.getId()) ? col.add(item) : col.document(item.getId()).set(item);
    }

    public Task<Void> deleteCourseTask(String id) {
        return AdminFunctions.deleteContent("schedule", id);   // fonction admin journalisée
    }

    public Task<?> saveExamTask(ExamItem item) {
        CollectionReference col = db.collection("exams");
        return Texts.isBlank(item.getId()) ? col.add(item) : col.document(item.getId()).set(item);
    }

    public Task<Void> deleteExamTask(String id) {
        return AdminFunctions.deleteContent("exams", id);   // fonction admin journalisée
    }
}
