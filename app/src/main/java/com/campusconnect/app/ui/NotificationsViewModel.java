package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.CampusNotification;
import com.campusconnect.app.data.NotificationType;
import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class NotificationsViewModel extends ViewModel {

    private final MutableLiveData<List<CampusNotification>> notifications = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<NotificationType> selectedFilter = new MutableLiveData<>(null);
    private final MutableLiveData<Integer> unreadCount = new MutableLiveData<>(0);

    public NotificationsViewModel() {
        loadDefaultNotifications();
    }

    private void loadDefaultNotifications() {
        long now = Timestamp.now().getSeconds();
        long oneHour = 3600L;
        long oneDay = 86400L;

        publish(new ArrayList<>(Arrays.asList(
                new CampusNotification(
                        "n_1",
                        "Nouvelle offre de stage PFE - Capgemini",
                        "Capgemini recrute un stagiaire PFE Développeur Mobile Android (Kotlin/Compose). Postulez dès maintenant !",
                        NotificationType.JOB,
                        "job_1",
                        new Timestamp(now - oneHour * 2, 0),
                        false),
                new CampusNotification(
                        "n_2",
                        "Maintenance réseau Wi-Fi Campus",
                        "Une interruption temporaire des services Wi-Fi aura lieu ce samedi entre 02h et 04h du matin.",
                        NotificationType.ANNOUNCEMENT,
                        "u_1",
                        new Timestamp(now - oneHour * 5, 0),
                        false),
                new CampusNotification(
                        "n_3",
                        "Nouveau message privé",
                        "Karim I. vous a envoyé un message concernant la séance de révision.",
                        NotificationType.MESSAGE,
                        "conv_1",
                        new Timestamp(now - oneDay * 1, 0),
                        true),
                new CampusNotification(
                        "n_4",
                        "Inscriptions aux examens de rattrapage",
                        "Les inscriptions pour la session de rattrapage ouvrent la semaine prochaine. Vérifiez votre espace étudiant.",
                        NotificationType.ANNOUNCEMENT,
                        "a_2",
                        new Timestamp(now - oneDay * 2, 0),
                        true),
                new CampusNotification(
                        "n_5",
                        "Conférence Hackathon & IA EMSI",
                        "Ne manquez pas la grande conférence annuelle sur l'Intelligence Artificielle et le Hackathon étudiant au Centre Culturel.",
                        NotificationType.EVENT,
                        "ev_1",
                        new Timestamp(now - oneDay * 3, 0),
                        true))));
    }

    public LiveData<List<CampusNotification>> getNotifications() { return notifications; }

    public LiveData<NotificationType> getSelectedFilter() { return selectedFilter; }

    /** Nombre de notifications non lues (mis à jour à chaque changement de la liste). */
    public LiveData<Integer> getUnreadCount() { return unreadCount; }

    public void setFilter(NotificationType type) {
        selectedFilter.setValue(selectedFilter.getValue() == type ? null : type);
    }

    public void markAsRead(String id) {
        List<CampusNotification> list = current();
        for (int i = 0; i < list.size(); i++) {
            CampusNotification n = list.get(i);
            if (n.getId().equals(id)) {
                list.set(i, asRead(n));
                publish(list);
                return;
            }
        }
    }

    public void markAllAsRead() {
        List<CampusNotification> list = current();
        for (int i = 0; i < list.size(); i++) list.set(i, asRead(list.get(i)));
        publish(list);
    }

    private List<CampusNotification> current() {
        List<CampusNotification> v = notifications.getValue();
        return v == null ? new ArrayList<>() : new ArrayList<>(v); // copie : LiveData ne notifie que sur nouvelle valeur
    }

    private void publish(List<CampusNotification> list) {
        int unread = 0;
        for (CampusNotification n : list) if (!n.isRead()) unread++;
        notifications.setValue(list);
        unreadCount.setValue(unread);
    }

    private static CampusNotification asRead(CampusNotification n) {
        return new CampusNotification(n.getId(), n.getTitle(), n.getBody(), n.getType(), n.getTargetId(), n.getTimestamp(), true);
    }
}
