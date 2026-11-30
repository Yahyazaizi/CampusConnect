package com.campusconnect.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Announcement;
import com.campusconnect.app.data.AnnouncementCategory;
import com.campusconnect.app.data.AnnouncementEngine;
import com.campusconnect.app.data.AnnouncementForm;
import com.campusconnect.app.data.AnnouncementPriority;
import com.campusconnect.app.data.AnnouncementState;
import com.campusconnect.app.data.Permission;
import com.campusconnect.app.data.Permissions;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.databinding.FragmentAnnouncementDetailBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

/** Détail d'une annonce : lecture, favori, « marquer non lue », modification / suppression admin (ancien AnnouncementDetailScreen). */
public class AnnouncementDetailFragment extends Fragment {
    public static final String ARG_ID = "id";

    private FragmentAnnouncementDetailBinding binding;
    private AnnouncementsViewModel vm;
    private ProfileViewModel profileVm;
    private String id = "";
    private boolean autoReadHandled = false;       // LaunchedEffect(a?.id) : une seule fois quand l'annonce devient disponible
    private android.app.Dialog confirmDialog;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentAnnouncementDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "announcements", AnnouncementsViewModel.class);
        profileVm = SessionViewModels.get(this, "profile", ProfileViewModel.class);
        id = requireArguments().getString(ARG_ID, "");

        vm.ensureLoaded(id);                                             // LaunchedEffect(id)
        binding.back.setOnClickListener(v -> Routes.back(v));
        binding.favorite.setOnClickListener(v -> vm.toggleFavorite(id));
        binding.markUnread.setOnClickListener(v -> vm.setRead(id, false));
        binding.edit.setOnClickListener(v -> {
            Announcement a = vm.find(id);
            if (a == null) return;
            String expires = "";
            if (a.getExpiresAt() != null) {
                expires = Instant.ofEpochMilli(a.getExpiresAt().toDate().getTime() - 1).atZone(ZoneId.systemDefault()).toLocalDate().toString();
            }
            AnnouncementForm form = new AnnouncementForm(a.getId(), a.getTitle(), a.getBody(),
                    AnnouncementCategory.from(a.getCategory()).name(), AnnouncementPriority.from(a.getPriority()).name(), expires);
            AnnouncementFormDialog.show(this, vm, currentRole(), form);
        });
        binding.delete.setOnClickListener(v -> {
            if (confirmDialog != null) confirmDialog.dismiss();
            confirmDialog = new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.ann_delete_title).setMessage(R.string.ann_delete_text)
                    .setPositiveButton(R.string.admin_delete, (d, w) -> vm.delete(id, currentRole(), () -> { if (binding != null) Routes.back(binding.getRoot()); }))
                    .setNegativeButton(R.string.action_cancel, null)
                    .show();
        });

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getItems().observe(owner, x -> render());
        vm.getUrgentRaw().observe(owner, x -> render());
        vm.getFetched().observe(owner, x -> render());
        vm.getStates().observe(owner, x -> render());
        vm.isBusy().observe(owner, x -> render());
        vm.getAdminMessage().observe(owner, x -> render());
        profileVm.getRole().observe(owner, x -> render());
        render();
    }

    private Role currentRole() {
        Role r = profileVm.getRole().getValue();
        return r == null ? Role.ETUDIANT : r;
    }

    private void render() {
        if (binding == null) return;
        boolean isAdmin = Permissions.has(currentRole(), Permission.PUBLISH_ANNOUNCEMENT);
        Map<String, AnnouncementState> states = vm.getStates().getValue();
        if (states == null) states = Collections.emptyMap();
        String adminMessage = vm.getAdminMessage().getValue();
        Announcement a = vm.find(id);
        AnnouncementState st = states.get(id);

        // L'ouverture du détail marque l'annonce comme lue (une seule fois)
        if (a != null && !autoReadHandled) {
            autoReadHandled = true;
            if (st == null || !st.getRead()) vm.setRead(id, true);
        }

        binding.adminMessage.setVisibility(adminMessage != null ? View.VISIBLE : View.GONE);
        binding.adminMessage.setText(adminMessage == null ? "" : adminMessage);
        boolean has = a != null;
        binding.favorite.setVisibility(has ? View.VISIBLE : View.GONE);
        boolean fav = st != null && st.getFavorite();
        binding.favorite.setImageResource(fav ? R.drawable.ic_star : R.drawable.ic_star_border);
        binding.favorite.setContentDescription(getString(fav ? R.string.ann_favorite_remove : R.string.ann_favorite_add));

        boolean missing = !has && vm.isMissing(id);
        binding.missing.setVisibility(missing ? View.VISIBLE : View.GONE);
        binding.loading.setVisibility(!has && !missing ? View.VISIBLE : View.GONE);
        binding.contentScroll.setVisibility(has ? View.VISIBLE : View.GONE);
        binding.markUnread.setVisibility(has ? View.VISIBLE : View.GONE);
        binding.adminActions.setVisibility(has && isAdmin ? View.VISIBLE : View.GONE);
        binding.edit.setEnabled(true);
        if (!has) return;

        AnnouncementPriority priority = AnnouncementPriority.from(a.getPriority());
        boolean expired = AnnouncementEngine.isExpired(a, System.currentTimeMillis());
        SimpleDateFormat dateFmt = AnnouncementUi.detailFormat();
        binding.category.setText(AnnouncementCategory.from(a.getCategory()).getLabel());
        binding.priority.setVisibility(priority != AnnouncementPriority.NORMALE ? View.VISIBLE : View.GONE);
        binding.priority.setText(priority.getLabel().toUpperCase(Locale.FRANCE));
        binding.expired.setVisibility(expired ? View.VISIBLE : View.GONE);
        binding.title.setText(a.getTitle());
        String author = a.getAuthorName();
        boolean hasAuthor = author != null && !author.trim().isEmpty();
        binding.published.setText(hasAuthor ? getString(R.string.ann_published_by_fmt, AnnouncementUi.formatDate(a), author)
                : getString(R.string.ann_published_fmt, AnnouncementUi.formatDate(a)));
        binding.modified.setVisibility(a.getUpdatedAt() != null ? View.VISIBLE : View.GONE);
        if (a.getUpdatedAt() != null) binding.modified.setText(getString(R.string.ann_modified_fmt, dateFmt.format(a.getUpdatedAt().toDate())));
        binding.validUntil.setVisibility(a.getExpiresAt() != null ? View.VISIBLE : View.GONE);
        if (a.getExpiresAt() != null) binding.validUntil.setText(getString(R.string.ann_valid_until_fmt,
                dateFmt.format(new Date(a.getExpiresAt().toDate().getTime() - 1))));
        binding.body.setText(a.getBody());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (confirmDialog != null) { confirmDialog.dismiss(); confirmDialog = null; }
        binding = null;
    }
}
