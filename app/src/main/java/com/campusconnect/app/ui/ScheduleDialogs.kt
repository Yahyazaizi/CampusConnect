package com.campusconnect.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.campusconnect.app.data.CourseForm
import com.campusconnect.app.data.ExamForm
import com.campusconnect.app.data.FieldErrors
import com.campusconnect.app.data.SF

@Composable
private fun FormField(
    label: String, value: String, onChange: (String) -> Unit, error: String?,
    keyboardType: KeyboardType = KeyboardType.Text, singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = singleLine,
        isError = error != null, supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Ajout / modification d'un cours (administrateur). [onSave] renvoie les erreurs de champs (vide = accepté). */
@Composable
fun CourseDialog(initial: CourseForm, busy: Boolean, onDismiss: () -> Unit, onSave: (CourseForm) -> FieldErrors) {
    var form by remember { mutableStateOf(initial) }
    var errors by remember { mutableStateOf<FieldErrors>(emptyMap()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Ajouter un cours" else "Modifier le cours") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FormField("Matière", form.course, { form = form.copy(course = it) }, errors[SF.COURSE])
                FormField("Enseignant (facultatif)", form.teacher, { form = form.copy(teacher = it) }, errors[SF.TEACHER])
                FormField("Salle", form.room, { form = form.copy(room = it) }, errors[SF.ROOM])
                FormField("Jour (ex. Lundi)", form.day, { form = form.copy(day = it) }, errors[SF.DAY])
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) { FormField("Début (08:30)", form.start, { form = form.copy(start = it) }, errors[SF.START]) }
                    Column(Modifier.weight(1f)) { FormField("Fin (10:30)", form.end, { form = form.copy(end = it) }, errors[SF.END]) }
                }
                FormField("Filière (vide = toutes)", form.filiere, { form = form.copy(filiere = it) }, errors[SF.FILIERE])
                FormField("Année 1-7 (vide = toutes)", form.annee, { form = form.copy(annee = it.filter(Char::isDigit).take(1)) }, errors[SF.ANNEE], KeyboardType.Number)
                FormField("Groupe (vide = tous)", form.group, { form = form.copy(group = it) }, errors[SF.GROUP])
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = { errors = onSave(form) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun ExamDialog(initial: ExamForm, busy: Boolean, onDismiss: () -> Unit, onSave: (ExamForm) -> FieldErrors) {
    var form by remember { mutableStateOf(initial) }
    var errors by remember { mutableStateOf<FieldErrors>(emptyMap()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Ajouter un examen / événement" else "Modifier") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = form.type == "EXAMEN", onClick = { form = form.copy(type = "EXAMEN") }, label = { Text("Examen") })
                    FilterChip(selected = form.type == "EVENEMENT", onClick = { form = form.copy(type = "EVENEMENT") }, label = { Text("Événement") })
                }
                FormField("Titre", form.title, { form = form.copy(title = it) }, errors[SF.TITLE])
                FormField("Date (2026-12-15)", form.date, { form = form.copy(date = it) }, errors[SF.DATE])
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) { FormField("Début (vide = journée)", form.start, { form = form.copy(start = it) }, errors[SF.START]) }
                    Column(Modifier.weight(1f)) { FormField("Fin", form.end, { form = form.copy(end = it) }, errors[SF.END]) }
                }
                FormField("Salle", form.room, { form = form.copy(room = it) }, errors[SF.ROOM])
                FormField("Filière (vide = toutes)", form.filiere, { form = form.copy(filiere = it) }, errors[SF.FILIERE])
                FormField("Année 1-7 (vide = toutes)", form.annee, { form = form.copy(annee = it.filter(Char::isDigit).take(1)) }, errors[SF.ANNEE], KeyboardType.Number)
                FormField("Groupe (vide = tous)", form.group, { form = form.copy(group = it) }, errors[SF.GROUP])
                FormField("Description (facultatif)", form.description, { form = form.copy(description = it) }, errors[SF.DESCRIPTION], singleLine = false)
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = { errors = onSave(form) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
