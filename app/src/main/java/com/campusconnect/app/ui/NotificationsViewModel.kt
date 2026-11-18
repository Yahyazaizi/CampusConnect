package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.campusconnect.app.data.CampusNotification
import com.campusconnect.app.data.NotificationType
import com.google.firebase.Timestamp

class NotificationsViewModel : ViewModel() {

    val notifications = mutableStateListOf<CampusNotification>()
    var selectedFilter by mutableStateOf<NotificationType?>(null)
        private set

    init {
        loadDefaultNotifications()
    }

    private fun loadDefaultNotifications() {
        val now = Timestamp.now().seconds
        val oneHour = 3600L
        val oneDay = 86400L

        notifications.clear()
        notifications.addAll(
            listOf(
                CampusNotification(
                    id = "n_1",
                    title = "Nouvelle offre de stage PFE - Capgemini",
                    body = "Capgemini recrute un stagiaire PFE Développeur Mobile Android (Kotlin/Compose). Postulez dès maintenant !",
                    type = NotificationType.JOB,
                    targetId = "job_1",
                    timestamp = Timestamp(now - oneHour * 2, 0),
                    isRead = false
                ),
                CampusNotification(
                    id = "n_2",
                    title = "Maintenance réseau Wi-Fi Campus",
                    body = "Une interruption temporaire des services Wi-Fi aura lieu ce samedi entre 02h et 04h du matin.",
                    type = NotificationType.ANNOUNCEMENT,
                    targetId = "u_1",
                    timestamp = Timestamp(now - oneHour * 5, 0),
                    isRead = false
                ),
                CampusNotification(
                    id = "n_3",
                    title = "Nouveau message privé",
                    body = "Karim I. vous a envoyé un message concernant la séance de révision.",
                    type = NotificationType.MESSAGE,
                    targetId = "conv_1",
                    timestamp = Timestamp(now - oneDay * 1, 0),
                    isRead = true
                ),
                CampusNotification(
                    id = "n_4",
                    title = "Inscriptions aux examens de rattrapage",
                    body = "Les inscriptions pour la session de rattrapage ouvrent la semaine prochaine. Vérifiez votre espace étudiant.",
                    type = NotificationType.ANNOUNCEMENT,
                    targetId = "a_2",
                    timestamp = Timestamp(now - oneDay * 2, 0),
                    isRead = true
                ),
                CampusNotification(
                    id = "n_5",
                    title = "Conférence Hackathon & IA EMSI",
                    body = "Ne manquez pas la grande conférence annuelle sur l'Intelligence Artificielle et le Hackathon étudiant au Centre Culturel.",
                    type = NotificationType.EVENT,
                    targetId = "ev_1",
                    timestamp = Timestamp(now - oneDay * 3, 0),
                    isRead = true
                )
            )
        )
    }

    val unreadCount: Int
        get() = notifications.count { !it.isRead }

    fun setFilter(type: NotificationType?) {
        selectedFilter = if (selectedFilter == type) null else type
    }

    fun markAsRead(id: String) {
        val index = notifications.indexOfFirst { it.id == id }
        if (index != -1) {
            notifications[index] = notifications[index].copy(isRead = true)
        }
    }

    fun markAllAsRead() {
        for (i in notifications.indices) {
            notifications[i] = notifications[i].copy(isRead = true)
        }
    }
}
