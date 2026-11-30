package com.campusconnect.app.ui;

import android.app.Dialog;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import com.campusconnect.app.data.EventFields;
import com.campusconnect.app.databinding.DialogCreateEventBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import java.util.Map;

/**
 * Dialogue « Nouvel événement » (ancien CreateEventDialog). Les champs vivent dans les EditText (≈ remember { mutableStateOf }),
 * les erreurs de validation / la création en cours viennent du ViewModel.
 */
final class CreateEventDialog {
    private CreateEventDialog() {}

    static void show(Fragment host, EventsViewModel vm) {
        DialogCreateEventBinding b = DialogCreateEventBinding.inflate(LayoutInflater.from(host.requireContext()));
        // Valeurs initiales de la version Compose : capacité « 50 », durée « 120 »
        b.capacityInput.setText("50");
        b.durationInput.setText("120");
        // it.take(n) : longueurs maximales (le filtre « chiffres seulement » est porté par inputType="number")
        limit(b.capacityInput, 5);
        limit(b.dateInput, 10);
        limit(b.timeInput, 5);
        limit(b.durationInput, 4);

        Dialog dialog = new MaterialAlertDialogBuilder(host.requireContext()).setView(b.getRoot()).create();

        Observer<Boolean> creatingObserver = creating -> {
            boolean busy = Boolean.TRUE.equals(creating);
            b.confirm.setEnabled(!busy);
            b.cancel.setEnabled(!busy);
            b.confirm.setText(busy ? "" : host.getString(com.campusconnect.app.R.string.event_create_confirm));
            b.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
            dialog.setCancelable(!busy);                       // onDismissRequest = { if (!creating) onDismiss() }
            dialog.setCanceledOnTouchOutside(!busy);
        };
        Observer<Map<String, String>> errorsObserver = errors -> {
            set(b.titleLayout, errors, EventFields.TITLE);
            set(b.locationLayout, errors, EventFields.LOCATION);
            set(b.descriptionLayout, errors, EventFields.DESCRIPTION);
            set(b.capacityLayout, errors, EventFields.CAPACITY);
            set(b.dateLayout, errors, EventFields.DATE);
            set(b.timeLayout, errors, EventFields.TIME);
            set(b.durationLayout, errors, EventFields.DURATION);
        };
        Observer<String> createErrorObserver = err -> {
            b.createError.setVisibility(err == null ? View.GONE : View.VISIBLE);
            b.createError.setText(err == null ? "" : err);
        };
        vm.isCreating().observe(host.getViewLifecycleOwner(), creatingObserver);
        vm.getCreateErrors().observe(host.getViewLifecycleOwner(), errorsObserver);
        vm.getCreateError().observe(host.getViewLifecycleOwner(), createErrorObserver);
        dialog.setOnDismissListener(d -> {
            vm.isCreating().removeObserver(creatingObserver);
            vm.getCreateErrors().removeObserver(errorsObserver);
            vm.getCreateError().removeObserver(createErrorObserver);
        });

        b.cancel.setOnClickListener(v -> dialog.dismiss());
        b.confirm.setOnClickListener(v -> vm.createEvent(
                text(b.titleInput), text(b.descriptionInput), text(b.locationInput), text(b.capacityInput),
                text(b.dateInput), text(b.timeInput), text(b.durationInput), dialog::dismiss));
        dialog.show();
    }

    private static String text(EditText e) { return e.getText() == null ? "" : e.getText().toString(); }

    private static void limit(EditText e, int max) { e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(max)}); }

    private static void set(TextInputLayout layout, @Nullable Map<String, String> errors, String key) {
        String msg = errors == null ? null : errors.get(key);
        layout.setError(msg);                                   // isError + supportingText
        layout.setErrorEnabled(msg != null);
    }
}
