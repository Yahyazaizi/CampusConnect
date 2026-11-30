package com.campusconnect.app.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StyleRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Announcement;
import com.campusconnect.app.data.AnnouncementCategory;
import com.campusconnect.app.data.AnnouncementEngine;
import com.campusconnect.app.data.AnnouncementForm;
import com.campusconnect.app.data.AnnouncementMode;
import com.campusconnect.app.data.AnnouncementPriority;
import com.campusconnect.app.data.AnnouncementQuery;
import com.campusconnect.app.data.AnnouncementState;
import com.campusconnect.app.data.Permission;
import com.campusconnect.app.data.Permissions;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.databinding.FragmentAnnouncementsBinding;
import com.campusconnect.app.databinding.ItemAnnouncementBinding;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Liste des annonces : recherche, filtres, urgentes, chargement progressif, actions admin (ancien AnnouncementsScreen). */
public class AnnouncementsFragment extends Fragment {
    private static final int NEAR_END_DP = 330;   // ≈ « les 3 derniers éléments visibles » (last >= totalItemsCount - 3)

    private FragmentAnnouncementsBinding binding;
    private AnnouncementsViewModel vm;
    private ProfileViewModel profileVm;
    private boolean suppress = false;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentAnnouncementsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "announcements", AnnouncementsViewModel.class);
        profileVm = SessionViewModels.get(this, "profile", ProfileViewModel.class);

        binding.back.setOnClickListener(v -> Routes.back(v));
        binding.refresh.setOnClickListener(v -> vm.refresh());
        binding.adminMessageOk.setOnClickListener(v -> vm.clearAdminMessage());
        binding.newAnnouncement.setOnClickListener(v -> AnnouncementFormDialog.show(this, vm, currentRole(), new AnnouncementForm()));
        binding.showExpired.setOnCheckedChangeListener((b, checked) -> { if (!suppress) vm.setShowExpired(checked); });
        binding.markAllRead.setOnClickListener(v -> vm.markAllRead());
        binding.search.setFilters(new InputFilter[0]);
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                if (suppress) return;
                AnnouncementQuery q = query();
                vm.updateQuery(new AnnouncementQuery(e.toString(), q.getCategory(), q.getMode()));
            }
        });
        binding.clearSearch.setOnClickListener(v -> {
            AnnouncementQuery q = query();
            vm.updateQuery(new AnnouncementQuery("", q.getCategory(), q.getMode()));
        });
        binding.scroll.setOnScrollChangeListener((android.view.View.OnScrollChangeListener) (v, x, y, ox, oy) -> checkNearEnd());

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getItems().observe(owner, x -> render());
        vm.getUrgentRaw().observe(owner, x -> render());       // observé : urgent() est recalculé à chaque changement
        vm.getStates().observe(owner, x -> render());
        vm.getQuery().observe(owner, x -> render());
        vm.getShowExpired().observe(owner, x -> render());
        vm.isLoading().observe(owner, x -> render());
        vm.isLoadingMore().observe(owner, x -> render());
        vm.getError().observe(owner, x -> render());
        vm.getHasMore().observe(owner, x -> render());
        vm.getSkipped().observe(owner, x -> render());
        vm.isBusy().observe(owner, x -> render());
        vm.getAdminMessage().observe(owner, x -> render());
        profileVm.getRole().observe(owner, x -> render());
        render();
    }

    private Role currentRole() {
        Role r = profileVm.getRole().getValue();
        return r == null ? Role.ETUDIANT : r;
    }

    private AnnouncementQuery query() {
        AnnouncementQuery q = vm.getQuery().getValue();
        return q == null ? new AnnouncementQuery() : q;
    }

    private static boolean bool(@Nullable Boolean b, boolean def) { return b == null ? def : b; }

    private void render() {
        if (binding == null) return;
        final Role role = currentRole();
        boolean isAdmin = Permissions.has(role, Permission.PUBLISH_ANNOUNCEMENT);   // affichage seulement ; les règles décident
        List<Announcement> items = vm.getItems().getValue();
        if (items == null) items = Collections.emptyList();
        Map<String, AnnouncementState> states = vm.getStates().getValue();
        if (states == null) states = Collections.emptyMap();
        AnnouncementQuery query = query();
        boolean showExpired = bool(vm.getShowExpired().getValue(), false);
        boolean loading = bool(vm.isLoading().getValue(), true);
        boolean loadingMore = bool(vm.isLoadingMore().getValue(), false);
        String error = vm.getError().getValue();
        boolean hasMore = bool(vm.getHasMore().getValue(), false);
        Integer skippedValue = vm.getSkipped().getValue();
        int skipped = skippedValue == null ? 0 : skippedValue;
        String adminMessage = vm.getAdminMessage().getValue();
        long now = System.currentTimeMillis();
        List<Announcement> visible = vm.visible(isAdmin);
        List<Announcement> urgent = query.isDefault() ? vm.urgent() : Collections.<Announcement>emptyList();
        Set<String> urgentIds = new HashSet<>();
        for (Announcement a : urgent) urgentIds.add(a.getId());

        binding.adminMessageCard.setVisibility(adminMessage != null ? View.VISIBLE : View.GONE);
        binding.adminMessage.setText(adminMessage == null ? "" : adminMessage);
        binding.adminRow.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
        suppress = true;
        binding.showExpired.setChecked(showExpired);
        if (!binding.search.getText().toString().equals(query.getText())) binding.search.setText(query.getText());
        suppress = false;
        binding.clearSearch.setVisibility(query.getText().isEmpty() ? View.GONE : View.VISIBLE);

        // Filtres : catégories
        binding.categories.removeAllViews();
        addFilter(binding.categories, getString(R.string.ann_all_categories), query.getCategory() == null,
                () -> vm.updateQuery(new AnnouncementQuery(query().getText(), null, query().getMode())));
        for (AnnouncementCategory c : AnnouncementCategory.values()) {
            addFilter(binding.categories, c.getLabel(), query.getCategory() == c,
                    () -> vm.updateQuery(new AnnouncementQuery(query().getText(), c, query().getMode())));
        }
        // Filtres : mode (tous / non lues / favoris…)
        binding.modes.removeAllViews();
        int unreadCount = vm.getUnreadCount();
        for (AnnouncementMode m : AnnouncementMode.values()) {
            String label = m == AnnouncementMode.UNREAD && unreadCount > 0 ? getString(R.string.ann_unread_count_fmt, m.getLabel(), unreadCount) : m.getLabel();
            addFilter(binding.modes, label, query.getMode() == m,
                    () -> vm.updateQuery(new AnnouncementQuery(query().getText(), query().getCategory(), m)));
        }
        binding.markAllRead.setVisibility(unreadCount > 0 ? View.VISIBLE : View.GONE);

        // Contenu
        LinearLayout content = binding.content;
        content.removeAllViews();
        if (loading) {
            ProgressBar pb = new ProgressBar(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
            lp.setMargins(0, dp(32), 0, dp(32));
            content.addView(pb, lp);
        } else if (error != null && items.isEmpty()) {
            LinearLayout body = card(content, 16, 8);
            addText(body, getString(R.string.ann_error_title), R.style.TextAppearance_Campus_TitleSmall, onSurface());
            addText(body, error, R.style.TextAppearance_Campus_BodyLarge, color(androidx.appcompat.R.attr.colorError));
            body.addView(button(R.string.state_retry, false, v -> vm.refresh()));
        } else {
            if (skipped > 0) addText(content, getString(R.string.ann_skipped_fmt, skipped), R.style.TextAppearance_Campus_BodySmall, onSurface());
            if (!urgent.isEmpty()) {
                addText(content, getString(R.string.ann_urgent_header), R.style.TextAppearance_Campus_TitleMedium, color(androidx.appcompat.R.attr.colorError));
                for (Announcement a : urgent) addAnnouncement(content, a, states.get(a.getId()), now, true);
                addText(content, getString(R.string.ann_all_header), R.style.TextAppearance_Campus_TitleMedium, onSurface());
            }
            if (visible.isEmpty()) {
                LinearLayout body = card(content, 16, 6);
                addText(body, getString(query.isDefault() ? R.string.ann_empty_default : R.string.ann_empty_filtered), R.style.TextAppearance_Campus_TitleSmall, onSurface());
                if (!query.isDefault()) {
                    addText(body, getString(hasMore ? R.string.ann_empty_loading_more : R.string.ann_empty_try_other), R.style.TextAppearance_Campus_BodyMedium, onSurface());
                    body.addView(button(R.string.ann_reset, true, v -> vm.updateQuery(new AnnouncementQuery())));
                }
            } else {
                for (Announcement a : visible) if (!urgentIds.contains(a.getId())) addAnnouncement(content, a, states.get(a.getId()), now, false);
            }
            if (error != null) {
                addText(content, error, R.style.TextAppearance_Campus_BodyLarge, color(androidx.appcompat.R.attr.colorError));
                content.addView(button(R.string.state_retry, true, v -> vm.refresh()));
            }
            if (loadingMore) {
                ProgressBar pb = new ProgressBar(requireContext());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(24), dp(24));
                lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
                lp.setMargins(0, dp(16), 0, dp(16));
                content.addView(pb, lp);
            } else if (hasMore) {
                MaterialButton more = button(R.string.ann_load_more, true, v -> vm.loadMore());
                more.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                content.addView(more);
            } else if (!items.isEmpty()) {
                addText(content, getString(R.string.ann_end), R.style.TextAppearance_Campus_BodySmall, onSurface());
            }
        }
        binding.scroll.post(this::checkNearEnd);   // LaunchedEffect(nearEnd, items.size, hasMore)
    }

    /** Chargement progressif : quand la fin de la liste approche, on charge la page suivante. */
    private void checkNearEnd() {
        if (binding == null) return;
        View child = binding.scroll.getChildAt(0);
        if (child == null) return;
        int distance = child.getBottom() - (binding.scroll.getScrollY() + binding.scroll.getHeight());
        if (distance <= dp(NEAR_END_DP) && bool(vm.getHasMore().getValue(), false)) vm.loadMore();
    }

    private void addAnnouncement(LinearLayout parent, Announcement a, @Nullable AnnouncementState state, long now, boolean urgentStyle) {
        ItemAnnouncementBinding c = ItemAnnouncementBinding.inflate(getLayoutInflater(), parent, false);
        boolean unread = state == null || !state.getRead();                   // state?.read != true
        AnnouncementPriority priority = AnnouncementPriority.from(a.getPriority());
        boolean expired = AnnouncementEngine.isExpired(a, now);
        if (urgentStyle) c.card.setCardBackgroundColor(color(com.google.android.material.R.attr.colorErrorContainer));
        c.unreadDot.setVisibility(unread ? View.VISIBLE : View.GONE);
        c.category.setText(AnnouncementCategory.from(a.getCategory()).getLabel());
        c.priority.setVisibility(priority != AnnouncementPriority.NORMALE ? View.VISIBLE : View.GONE);
        c.priority.setText(priority == AnnouncementPriority.URGENTE ? R.string.ann_urgent_badge : R.string.ann_important_badge);
        c.expired.setVisibility(expired ? View.VISIBLE : View.GONE);
        c.title.setText(a.getTitle());
        AnnouncementUi.setBold(c.title, unread);
        c.snippet.setText(AnnouncementEngine.snippet(a.getBody()));
        String author = a.getAuthorName();
        c.date.setText(author == null || author.trim().isEmpty() ? AnnouncementUi.formatDate(a)
                : getString(R.string.ann_date_author_fmt, AnnouncementUi.formatDate(a), author));
        boolean fav = state != null && state.getFavorite();
        c.favorite.setImageResource(fav ? R.drawable.ic_star : R.drawable.ic_star_border);
        c.favorite.setContentDescription(getString(fav ? R.string.ann_favorite_remove : R.string.ann_favorite_add));
        c.favorite.setOnClickListener(v -> vm.toggleFavorite(a.getId()));
        c.card.setOnClickListener(v -> Routes.go(v, Routes.announcement(a.getId())));
        parent.addView(c.getRoot());
    }

    // ------------------------------------------------------------------ utilitaires

    private void addFilter(ChipGroup group, String label, boolean selected, Runnable onClick) {
        Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(selected);
        chip.setOnClickListener(v -> onClick.run());
        group.addView(chip);
    }

    /** Card(padding, espacement) ajoutée au conteneur ; renvoie son corps. */
    private LinearLayout card(LinearLayout parent, int paddingDp, int spacingDp) {
        MaterialCardView card = new MaterialCardView(requireContext(), null, com.google.android.material.R.attr.materialCardViewFilledStyle);
        card.setRadius(dp(16));
        LinearLayout body = new LinearLayout(requireContext());
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(paddingDp), dp(paddingDp), dp(paddingDp), dp(paddingDp));
        body.setDividerDrawable(new android.graphics.drawable.GradientDrawable() {{ setSize(1, dp(spacingDp)); setColor(0); }});
        body.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        card.addView(body);
        parent.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return body;
    }

    private void addText(ViewGroup parent, String s, @StyleRes int appearance, int color) {
        TextView tv = new TextView(requireContext());
        tv.setTextAppearance(appearance);
        tv.setTextColor(color);
        tv.setText(s);
        parent.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private MaterialButton button(int label, boolean outlined, View.OnClickListener l) {
        MaterialButton btn = new MaterialButton(requireContext(), null,
                outlined ? com.google.android.material.R.attr.materialButtonOutlinedStyle : androidx.appcompat.R.attr.buttonStyle);
        btn.setText(label);
        btn.setOnClickListener(l);
        return btn;
    }

    private int color(int attr) { return MaterialColors.getColor(binding.getRoot(), attr); }
    private int onSurface() { return color(com.google.android.material.R.attr.colorOnSurface); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
