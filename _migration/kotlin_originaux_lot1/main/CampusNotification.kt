package com.campusconnect.app.data

import com.google.firebase.Timestamp

enum class NotificationType {
    ANNOUNCEMENT,
    JOB,
    MESSAGE,
    EVENT,
    SYSTEM
}

data class CampusNotification(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: NotificationType = NotificationType.ANNOUNCEMENT,
    val targetId: String = "", // announcementId, jobId, conversationId, etc.
    val timestamp: Timestamp = Timestamp.now(),
    val isRead: Boolean = false
)
