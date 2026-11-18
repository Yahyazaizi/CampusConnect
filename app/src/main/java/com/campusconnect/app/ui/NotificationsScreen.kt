package com.campusconnect.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.campusconnect.app.data.CampusNotification
import com.campusconnect.app.data.NotificationType
import com.campusconnect.app.ui.theme.EmsiGold
import com.campusconnect.app.ui.theme.EmsiPrimaryGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(
    vm: NotificationsViewModel,
    onOpenTarget: (NotificationType, String) -> Unit = { _, _ -> }
) {
    val allNotifications = vm.notifications
    val filter = vm.selectedFilter
    val filtered = if (filter == null) allNotifications else allNotifications.filter { it.type == filter }

    val nowSec = System.currentTimeMillis() / 1000
    val oneDaySec = 86400L

    val todayList = filtered.filter { nowSec - it.timestamp.seconds < oneDaySec }
    val yesterdayList = filtered.filter { nowSec - it.timestamp.seconds >= oneDaySec && nowSec - it.timestamp.seconds < oneDaySec * 2 }
    val earlierList = filtered.filter { nowSec - it.timestamp.seconds >= oneDaySec * 2 }

    Column(Modifier.fillMaxSize()) {
        // En-tête du centre de notifications
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Notifications", style = MaterialTheme.typography.headlineLarge)
                    if (vm.unreadCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                "${vm.unreadCount} nouvelle${if (vm.unreadCount > 1) "s" else ""}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                Text("Vos alertes et actualités du campus", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (vm.unreadCount > 0) {
                IconButton(onClick = vm::markAllAsRead) {
                    Icon(Icons.Default.CheckCircle, "Tout marquer comme lu", tint = EmsiPrimaryGreen)
                }
            }
        }

        // Filtres par type
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 12.dp)
        ) {
            item {
                FilterChip(
                    selected = filter == null,
                    onClick = { vm.setFilter(null) },
                    label = { Text("Toutes") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmsiPrimaryGreen,
                        selectedLabelColor = Color.White
                    )
                )
            }
            item {
                FilterChip(
                    selected = filter == NotificationType.JOB,
                    onClick = { vm.setFilter(NotificationType.JOB) },
                    label = { Text("Offres 💼") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmsiPrimaryGreen,
                        selectedLabelColor = Color.White
                    )
                )
            }
            item {
                FilterChip(
                    selected = filter == NotificationType.ANNOUNCEMENT,
                    onClick = { vm.setFilter(NotificationType.ANNOUNCEMENT) },
                    label = { Text("Annonces 📢") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmsiPrimaryGreen,
                        selectedLabelColor = Color.White
                    )
                )
            }
            item {
                FilterChip(
                    selected = filter == NotificationType.MESSAGE,
                    onClick = { vm.setFilter(NotificationType.MESSAGE) },
                    label = { Text("Messages 💬") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmsiPrimaryGreen,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Notifications, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.height(12.dp))
                    Text("Aucune notification", style = MaterialTheme.typography.titleMedium)
                    Text("Vous êtes à jour !", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (todayList.isNotEmpty()) {
                    item { SectionHeader("AUJOURD'HUI") }
                    items(todayList, key = { it.id }) { n ->
                        NotificationCard(n, onClick = {
                            vm.markAsRead(n.id)
                            onOpenTarget(n.type, n.targetId)
                        })
                    }
                }
                if (yesterdayList.isNotEmpty()) {
                    item { SectionHeader("HIER") }
                    items(yesterdayList, key = { it.id }) { n ->
                        NotificationCard(n, onClick = {
                            vm.markAsRead(n.id)
                            onOpenTarget(n.type, n.targetId)
                        })
                    }
                }
                if (earlierList.isNotEmpty()) {
                    item { SectionHeader("PLUS ANCIEN") }
                    items(earlierList, key = { it.id }) { n ->
                        NotificationCard(n, onClick = {
                            vm.markAsRead(n.id)
                            onOpenTarget(n.type, n.targetId)
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun NotificationCard(notification: CampusNotification, onClick: () -> Unit) {
    val dateFmt = SimpleDateFormat("HH:mm", Locale.FRANCE)
    val timeStr = dateFmt.format(Date(notification.timestamp.seconds * 1000))

    val (icon, iconBg, iconTint) = when (notification.type) {
        NotificationType.JOB -> Triple(Icons.Default.Work, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        NotificationType.ANNOUNCEMENT -> Triple(Icons.Default.Campaign, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        NotificationType.MESSAGE -> Triple(Icons.AutoMirrored.Filled.Chat, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        NotificationType.EVENT -> Triple(Icons.Default.Event, EmsiGold.copy(alpha = 0.2f), EmsiGold)
        NotificationType.SYSTEM -> Triple(Icons.Default.Notifications, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (!notification.isRead)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            else
                MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (!notification.isRead) 2.dp else 0.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (!notification.isRead) EmsiPrimaryGreen.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (!notification.isRead) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = notification.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }

            if (!notification.isRead) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(EmsiPrimaryGreen)
                )
            }
        }
    }
}
