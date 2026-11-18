package com.campusconnect.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.campusconnect.app.data.Fields

private enum class Mode { LOGIN, REGISTER, RESET }

@Composable
fun AuthScreen(vm: AuthViewModel) {
    var mode by remember { mutableStateOf(Mode.LOGIN) }
    var nom by remember { mutableStateOf("") }
    var prenom by remember { mutableStateOf("") }
    var filiere by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    fun switchTo(m: Mode) {
        vm.clearMessages()
        password = ""
        confirm = ""
        mode = m
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("CampusConnect", style = MaterialTheme.typography.headlineLarge)
        Text(
            when (mode) {
                Mode.LOGIN -> "Ta vie étudiante, au même endroit"
                Mode.REGISTER -> "Créer un compte étudiant"
                Mode.RESET -> "Réinitialiser le mot de passe"
            },
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(24.dp))

        if (mode == Mode.REGISTER) {
            AuthField("Nom", nom, { nom = it }, vm.fieldErrors[Fields.NOM])
            AuthField("Prénom", prenom, { prenom = it }, vm.fieldErrors[Fields.PRENOM])
            AuthField("Filière (ex. 3IIR, facultatif)", filiere, { filiere = it }, vm.fieldErrors[Fields.FILIERE])
        }
        AuthField(
            if (mode == Mode.REGISTER) "Email étudiant" else "Email",
            email, { email = it }, vm.fieldErrors[Fields.EMAIL], KeyboardType.Email
        )
        if (mode != Mode.RESET) {
            AuthField(
                if (mode == Mode.REGISTER) "Mot de passe (8 car. min., lettres + chiffres)" else "Mot de passe",
                password, { password = it }, vm.fieldErrors[Fields.PASSWORD], KeyboardType.Password,
                transformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailing = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            if (showPassword) "Masquer le mot de passe" else "Afficher le mot de passe"
                        )
                    }
                }
            )
        }
        if (mode == Mode.REGISTER) {
            AuthField(
                "Confirmer le mot de passe", confirm, { confirm = it }, vm.fieldErrors[Fields.CONFIRM],
                KeyboardType.Password,
                transformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation()
            )
        }

        vm.error?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        vm.info?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                when (mode) {
                    Mode.LOGIN -> vm.login(email, password)
                    Mode.REGISTER -> vm.register(nom, prenom, email, password, confirm, filiere)
                    Mode.RESET -> vm.sendPasswordReset(email)
                }
            },
            enabled = !vm.loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (vm.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(
                when (mode) {
                    Mode.LOGIN -> "Se connecter"
                    Mode.REGISTER -> "Créer mon compte"
                    Mode.RESET -> "Envoyer le lien"
                }
            )
        }

        when (mode) {
            Mode.LOGIN -> {
                TextButton(onClick = { switchTo(Mode.RESET) }) { Text("Mot de passe oublié ?") }
                TextButton(onClick = { switchTo(Mode.REGISTER) }) { Text("Pas de compte ? S'inscrire") }
            }
            Mode.REGISTER -> TextButton(onClick = { switchTo(Mode.LOGIN) }) { Text("J'ai déjà un compte") }
            Mode.RESET -> TextButton(onClick = { switchTo(Mode.LOGIN) }) { Text("Retour à la connexion") }
        }
    }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    error: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
    transformation: VisualTransformation = VisualTransformation.None,
    trailing: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = transformation,
        trailingIcon = trailing,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
    )
}
