package com.campusconnect.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusconnect.app.data.Fields
import com.campusconnect.app.data.Role
import java.text.SimpleDateFormat
import java.util.Locale

fun Role.label(): String = when (this) {
    Role.ETUDIANT -> "Étudiant"
    Role.ADMIN -> "Administrateur"
}

@Composable
fun ProfileScreen(vm: ProfileViewModel, authVm: AuthViewModel, onBack: () -> Unit, onLogout: () -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE) }

    DisposableEffect(Unit) { onDispose { vm.clearMessages() } }
    LaunchedEffect(profile?.photoUrl) { vm.loadPhoto(profile?.photoUrl.orEmpty(), force = true) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.uploadPhoto(context, uri)
    }

    val p = profile
    var nom by remember(p?.nom) { mutableStateOf(p?.nom.orEmpty()) }
    var prenom by remember(p?.prenom) { mutableStateOf(p?.prenom.orEmpty()) }
    var filiere by remember(p?.filiere) { mutableStateOf(p?.filiere.orEmpty()) }
    var annee by remember(p?.anneeEtude) { mutableStateOf(p?.anneeEtude?.takeIf { it > 0 }?.toString().orEmpty()) }
    var groupe by remember(p?.groupe) { mutableStateOf(p?.groupe.orEmpty()) }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
            Text("Mon profil", style = MaterialTheme.typography.headlineSmall)
        }

        if (!authVm.emailVerified) EmailVerificationBanner(authVm)

        // Photo
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                val bmp = vm.photo
                if (bmp != null) {
                    Image(bmp, "Photo de profil", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    val initials = ((p?.prenom?.firstOrNull()?.toString() ?: "") + (p?.nom?.firstOrNull()?.toString() ?: ""))
                        .uppercase().ifBlank { "?" }
                    Text(initials, style = MaterialTheme.typography.headlineMedium)
                }
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !vm.uploading
            ) {
                if (vm.uploading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text("Changer la photo")
            }
        }

        // Informations du compte (lecture seule)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p?.name?.ifBlank { null } ?: "Profil", style = MaterialTheme.typography.titleMedium)
                Text(p?.email?.ifBlank { null } ?: "—")
                Text("Rôle : ${vm.role.label()}")
                Text("Email : " + if (authVm.emailVerified) "vérifié ✅" else "non vérifié")
                p?.createdAt?.let { Text("Membre depuis le ${dateFmt.format(it.toDate())}") }
                Text("Identifiant : ${authVm.uid.orEmpty()}", style = MaterialTheme.typography.labelSmall)
            }
        }

        // Modification
        ProfileField("Nom", nom, { nom = it }, vm.fieldErrors[Fields.NOM])
        ProfileField("Prénom", prenom, { prenom = it }, vm.fieldErrors[Fields.PRENOM])
        ProfileField("Filière", filiere, { filiere = it }, vm.fieldErrors[Fields.FILIERE])
        ProfileField("Année d'étude (1 à 7)", annee, { annee = it.filter(Char::isDigit).take(1) }, vm.fieldErrors[Fields.ANNEE], KeyboardType.Number)
        ProfileField("Groupe", groupe, { groupe = it }, vm.fieldErrors[Fields.GROUPE])

        vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        vm.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        Button(
            onClick = { vm.save(nom, prenom, filiere, annee, groupe) },
            enabled = !vm.saving && p != null,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (vm.saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text("Enregistrer")
        }
        TextButton(onClick = { vm.refreshRole() }) { Text("Actualiser mes droits") }
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Se déconnecter") }
    }
}

@Composable
private fun ProfileField(
    label: String, value: String, onChange: (String) -> Unit, error: String?,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        isError = error != null, supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Bannière « email non vérifié » : n'empêche pas d'utiliser l'app (comptes existants conservés). */
@Composable
fun EmailVerificationBanner(authVm: AuthViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text("Email non vérifié", style = MaterialTheme.typography.titleSmall)
            Text("Clique sur le lien reçu par email pour confirmer ton adresse.", style = MaterialTheme.typography.bodyMedium)
            authVm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            authVm.info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = authVm::resendVerification, enabled = !authVm.loading) { Text("Renvoyer l'email") }
                TextButton(onClick = authVm::refreshVerification, enabled = !authVm.loading) { Text("J'ai vérifié") }
            }
        }
    }
}
