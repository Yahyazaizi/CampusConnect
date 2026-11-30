package com.campusconnect.app.ui;

import android.app.Dialog;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.widget.EditText;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import com.campusconnect.app.R;
import com.campusconnect.app.data.CourseForm;
import com.campusconnect.app.data.ExamForm;
import com.campusconnect.app.data.SF;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.DialogScheduleCourseBinding;
import com.campusconnect.app.databinding.DialogScheduleExamBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import java.util.Map;

/**
 * Dialogues d'ajout / modification d'un cours et d'un examen (ancien ScheduleDialogs.kt).
 * Les champs vivent dans les EditText (≈ {@code remember { mutableStateOf(initial) }}) ; « Enregistrer » renvoie les erreurs
 * de champs affichées sous chaque champ (supportingText) ; le dialogue reste ouvert jusqu'à ce que le ViewModel confirme
 * l'enregistrement en appelant {@code close}.
 */
final class ScheduleDialogs {
    private ScheduleDialogs() {}

    interface CourseSaver { Map<String, String> save(CourseForm form, Runnable close); }

    interface ExamSaver { Map<String, String> save(ExamForm form, Runnable close); }

    static Dialog showCourse(Fragment host, ScheduleViewModel vm, CourseForm initial, CourseSaver saver) {
        DialogScheduleCourseBinding b = DialogScheduleCourseBinding.inflate(LayoutInflater.from(host.requireContext()));
        b.dialogTitle.setText(Texts.isBlank(initial.getId()) ? R.string.sch_dlg_course_add : R.string.sch_dlg_course_edit);
        b.courseInput.setText(initial.getCourse());
        b.teacherInput.setText(initial.getTeacher());
        b.roomInput.setText(initial.getRoom());
        b.dayInput.setText(initial.getDay());
        b.startInput.setText(initial.getStart());
        b.endInput.setText(initial.getEnd());
        b.filiereInput.setText(initial.getFiliere());
        b.anneeInput.setText(initial.getAnnee());
        b.groupInput.setText(initial.getGroup());
        b.anneeInput.setFilters(new InputFilter[] {new InputFilter.LengthFilter(1)});   // it.filter(isDigit).take(1)

        Dialog dialog = new MaterialAlertDialogBuilder(host.requireContext()).setView(b.getRoot()).create();
        Observer<Boolean> busyObserver = busy -> b.confirm.setEnabled(!Boolean.TRUE.equals(busy));   // enabled = !busy
        vm.isBusy().observe(host.getViewLifecycleOwner(), busyObserver);
        dialog.setOnDismissListener(d -> vm.isBusy().removeObserver(busyObserver));

        b.cancel.setOnClickListener(v -> dialog.dismiss());
        b.confirm.setOnClickListener(v -> {
            CourseForm form = new CourseForm(initial.getId(), text(b.courseInput), text(b.teacherInput), text(b.roomInput),
                    text(b.dayInput), text(b.startInput), text(b.endInput), text(b.groupInput), text(b.filiereInput),
                    digit(b.anneeInput), initial.getDemo());
            Map<String, String> errors = saver.save(form, dialog::dismiss);
            set(b.courseLayout, errors, SF.COURSE);
            set(b.teacherLayout, errors, SF.TEACHER);
            set(b.roomLayout, errors, SF.ROOM);
            set(b.dayLayout, errors, SF.DAY);
            set(b.startLayout, errors, SF.START);
            set(b.endLayout, errors, SF.END);
            set(b.filiereLayout, errors, SF.FILIERE);
            set(b.anneeLayout, errors, SF.ANNEE);
            set(b.groupLayout, errors, SF.GROUP);
        });
        dialog.show();
        return dialog;
    }

    static Dialog showExam(Fragment host, ScheduleViewModel vm, ExamForm initial, ExamSaver saver) {
        DialogScheduleExamBinding b = DialogScheduleExamBinding.inflate(LayoutInflater.from(host.requireContext()));
        b.dialogTitle.setText(Texts.isBlank(initial.getId()) ? R.string.sch_dlg_exam_add : R.string.sch_dlg_exam_edit);
        if ("EVENEMENT".equals(initial.getType())) b.typeEvent.setChecked(true); else b.typeExam.setChecked(true);
        b.titleInput.setText(initial.getTitle());
        b.dateInput.setText(initial.getDate());
        b.startInput.setText(initial.getStart());
        b.endInput.setText(initial.getEnd());
        b.roomInput.setText(initial.getRoom());
        b.filiereInput.setText(initial.getFiliere());
        b.anneeInput.setText(initial.getAnnee());
        b.groupInput.setText(initial.getGroup());
        b.descriptionInput.setText(initial.getDescription());
        b.anneeInput.setFilters(new InputFilter[] {new InputFilter.LengthFilter(1)});

        Dialog dialog = new MaterialAlertDialogBuilder(host.requireContext()).setView(b.getRoot()).create();
        Observer<Boolean> busyObserver = busy -> b.confirm.setEnabled(!Boolean.TRUE.equals(busy));
        vm.isBusy().observe(host.getViewLifecycleOwner(), busyObserver);
        dialog.setOnDismissListener(d -> vm.isBusy().removeObserver(busyObserver));

        b.cancel.setOnClickListener(v -> dialog.dismiss());
        b.confirm.setOnClickListener(v -> {
            String type = b.typeEvent.isChecked() ? "EVENEMENT" : "EXAMEN";
            ExamForm form = new ExamForm(initial.getId(), text(b.titleInput), type, text(b.dateInput), text(b.startInput),
                    text(b.endInput), text(b.roomInput), text(b.filiereInput), digit(b.anneeInput), text(b.groupInput),
                    text(b.descriptionInput), initial.getDemo());
            Map<String, String> errors = saver.save(form, dialog::dismiss);
            set(b.titleLayout, errors, SF.TITLE);
            set(b.dateLayout, errors, SF.DATE);
            set(b.startLayout, errors, SF.START);
            set(b.endLayout, errors, SF.END);
            set(b.roomLayout, errors, SF.ROOM);
            set(b.filiereLayout, errors, SF.FILIERE);
            set(b.anneeLayout, errors, SF.ANNEE);
            set(b.groupLayout, errors, SF.GROUP);
            set(b.descriptionLayout, errors, SF.DESCRIPTION);
        });
        dialog.show();
        return dialog;
    }

    private static String text(EditText e) { return e.getText() == null ? "" : e.getText().toString(); }

    /** it.filter(Char::isDigit).take(1) */
    private static String digit(EditText e) {
        StringBuilder sb = new StringBuilder();
        for (char c : text(e).toCharArray()) if (Character.isDigit(c)) sb.append(c);
        return Texts.take(sb.toString(), 1);
    }

    private static void set(TextInputLayout layout, @Nullable Map<String, String> errors, String key) {
        String msg = errors == null ? null : errors.get(key);
        layout.setError(msg);                                   // isError + supportingText
        layout.setErrorEnabled(msg != null);
    }
}
