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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusconnect.app.data.AnnouncementEngine
import com.campusconnect.app.data.JobOpportunity
import com.campusconnect.app.ui.components.EmsiAvatar
import com.campusconnect.app.ui.components.EmsiBrandBadge
import com.campusconnect.app.ui.components.EmsiLogo
import com.campusconnect.app.ui.theme.EmsiPrimaryGreen

private data class QuickAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
fun HomeScreen(
    vm: CampusViewModel,
    authVm: AuthViewModel,
    announcementsVm: AnnouncementsViewModel,
    jobsVm: JobsViewModel,
    onOpenProfile: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenAnnouncement: (String) -> Unit,
    onOpenRides: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenEvents: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenJobs: () -> Unit,
    onOpenJobDetail: (String) -> Unit,
    onOpenAdmin: (() -> Unit)?,
    onLogout: () -> Unit
) {
    val announcements by vm.announcements.collectAsStateWithLifecycle()
    val jobs by jobsVm.jobs.collectAsStateWithLifecycle()
    val now = System.currentTimeMillis()
    val urgent = AnnouncementEngine.urgent(announcements, now)
    val latest = AnnouncementEngine.sortNewestFirst(announcements)
        .filter { !AnnouncementEngine.isExpired(it, now) && it.id !in urgent.map { u -> u.id } }
        .take(3)
    val uriHandler = LocalUriHandler.current

    val quickActions = buildList {
        add(QuickAction("Emploi du temps", Icons.Default.CalendarMonth, onOpenSchedule))
        add(QuickAction("Covoiturage", Icons.Default.DirectionsCar, onOpenRides))
        add(QuickAction("Événements", Icons.Default.Event, onOpenEvents))
        add(QuickAction("Assistant IA", Icons.Default.SmartToy, onOpenAssistant))
        if (onOpenAdmin != null) add(QuickAction("Espace Admin", Icons.Default.AdminPanelSettings, onOpenAdmin))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // En-tête EMSI et Profil
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmsiLogo(size = 40.dp)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenNotifications) {
                        Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Box(modifier = Modifier.clickable(onClick = onOpenProfile)) {
                        EmsiAvatar(
                            name = authVm.uid.orEmpty(),
                            photoUrl = null,
                            size = 38.dp
                        )
                    }
                }
            }
        }

        // Bannière de bienvenue personnalisée EMSI
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    EmsiBrandBadge("ÉCOLE MAROCAINE DES SCIENCES DE L'INGÉNIEUR")
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Bienvenue sur Campus Connect",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Votre portail étudiant unifié : stages, actualités, emploi du temps et vie de campus.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        if (!authVm.emailVerified) {
            item { EmailVerificationBanner(authVm) }
        }

        // Grille des raccourcis rapides
        item {
            Text("Accès Rapide", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.height(180.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                userScrollEnabled = false
            ) {
                items(quickActions) { action -> QuickActionCard(action) }
            }
        }

        // Offres d'emploi & stages recommandées (Aperçu)
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("💼 Opportunités à la une", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                TextButton(onClick = onOpenJobs) { Text("Voir tout") }
            }
        }

        item {
            val featuredJobs = jobs.take(3)
            if (featuredJobs.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(featuredJobs, key = { it.id }) { job ->
                        HomeJobCard(job = job, onClick = { onOpenJobDetail(job.id) })
                    }
                }
            }
        }

        // Annonces urgentes
        if (urgent.isNotEmpty()) {
            item { Text("🚨 Annonces urgentes", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.error) }
            items(urgent.take(3), key = { "u_" + it.id }) { a ->
                Card(
                    onClick = { onOpenAnnouncement(a.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(a.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(Modifier.height(4.dp))
                        Text(AnnouncementEngine.snippet(a.body, 100), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        // Actualités & Annonces récentes
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                val unread = announcementsVm.unreadCount
                Text("📢 Annonces du Campus" + if (unread > 0) " ($unread non lues)" else "", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                TextButton(onClick = onOpenAnnouncements) { Text("Voir tout") }
            }
        }

        if (latest.isEmpty() && urgent.isEmpty()) {
            item { EmptyState(message = "Aucune annonce pour le moment.") }
        }

        items(latest, key = { it.id }) { a ->
            Card(
                onClick = { onOpenAnnouncement(a.id) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(a.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(4.dp))
                    Text(AnnouncementEngine.snippet(a.body, 100), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        vm.newsError?.let { msg ->
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("📰 Actualités indisponibles : $msg", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::loadNews) { Text("Réessayer") }
                }
            }
        }

        if (vm.news.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text("📰 Actualités EMSI", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            items(vm.news) { n ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { runCatching { uriHandler.openUri(n.url) } },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Text(n.title, Modifier.padding(16.dp), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(action: QuickAction) {
    Card(
        onClick = action.onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(86.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(action.icon, contentDescription = null, tint = EmsiPrimaryGreen, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                text = action.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeJobCard(job: JobOpportunity, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .width(260.dp)
            .height(140.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = job.company,
                        style = MaterialTheme.typography.bodySmall,
                        color = EmsiPrimaryGreen
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = EmsiPrimaryGreen.copy(alpha = 0.12f)
            ) {
                Text(
                    text = job.contractType,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = EmsiPrimaryGreen
                )
            }

            Text(
                text = job.location,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
