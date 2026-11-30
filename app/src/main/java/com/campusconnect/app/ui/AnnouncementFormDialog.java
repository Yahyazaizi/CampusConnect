package com.campusconnect.app.ui;

import android.app.Dialog;
import android.view.LayoutInflater;
import android.view.View;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import com.campusconnect.app.R;
import com.campusconnect.app.data.AF;
import com.campusconnect.app.data.AnnouncementCategory;
import com.campusconnect.app.data.AnnouncementForm;
import com.campusconnect.app.data.AnnouncementPriority;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.DialogAnnouncementFormBinding;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import java.util.Map;

/** Formulaire de publication / modification d'une annonce (ancien AnnouncementDialog). */
final class AnnouncementFormDialog {
    private AnnouncementFormDialog() {}

    static void show(Fragment host, AnnouncementsViewModel vm, Role role, AnnouncementForm initial) {
        DialogAnnouncementFormBinding f = DialogAnnouncementFormBinding.inflate(LayoutInflater.from(host.requireContext()));
        final boolean isNew = Texts.isBlank(initial.getId());
        f.dialogTitle.setText(isNew ? R.string.ann_f_publish_title : R.string.ann_f_edit_title);
        f.confirm.setText(isNew ? R.string.ann_f_publish : R.string.ann_f_save);
        f.autoNotify.setVisibility(isNew ? View.VISIBLE : View.GONE);     // « Une notification est envoyée… » seulement à la création
        f.titleInput.setText(initial.getTitle());
        f.bodyInput.setText(initial.getBody());
        f.expiresInput.setText(initial.getExpires());

        final String[] category = {initial.getCategory()};
        final String[] priority = {initial.getPriority()};
        for (AnnouncementCategory c : AnnouncementCategory.values()) {
            Chip chip = new Chip(host.requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setText(c.getLabel());
            chip.setCheckable(true);
            chip.setChecked(c.name().equals(category[0]));
            chip.setOnClickListener(v -> category[0] = c.name());
            chip.setId(View.generateViewId());
            f.categories.addView(chip);
        }
        for (AnnouncementPriority p : AnnouncementPriority.values()) {
            Chip chip = new Chip(host.requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setText(p.getLabel());
            chip.setCheckable(true);
            chip.setChecked(p.name().equals(priority[0]));
            chip.setOnClickListener(v -> priority[0] = p.name());
            chip.setId(View.generateViewId());
            f.priorities.addView(chip);
        }

        Dialog dialog = new MaterialAlertDialogBuilder(host.requireContext()).setView(f.getRoot()).create();
        Observer<Boolean> busyObserver = busy -> f.confirm.setEnabled(!Boolean.TRUE.equals(busy));   // enabled = !busy
        vm.isBusy().observe(host.getViewLifecycleOwner(), busyObserver);
        dialog.setOnDismissListener(d -> vm.isBusy().removeObserver(busyObserver));

        f.cancel.setOnClickListener(v -> dialog.dismiss());
        f.confirm.setOnClickListener(v -> {
            AnnouncementForm form = new AnnouncementForm(initial.getId(), text(f.titleInput), text(f.bodyInput),
                    category[0], priority[0], text(f.expiresInput));
            Map<String, String> errors = vm.save(form, role, dialog::dismiss);    // errors = onSave(form)
            setError(f.titleInputLayout, errors.get(AF.TITLE));
            setError(f.bodyInputLayout, errors.get(AF.BODY));
            setError(f.expiresInputLayout, errors.get(AF.EXPIRES));
        });
        dialog.show();
    }

    private static String text(android.widget.TextView v) { return v.getText() == null ? "" : v.getText().toString(); }

    private static void setError(TextInputLayout layout, String msg) {
        layout.setError(msg);
        layout.setErrorEnabled(msg != null);
    }
}
