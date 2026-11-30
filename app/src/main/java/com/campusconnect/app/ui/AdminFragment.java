package com.campusconnect.app.ui;

import android.app.Dialog;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StyleRes;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import com.campusconnect.app.R;
import com.campusconnect.app.data.AdminAccess;
import com.campusconnect.app.data.AdminList;
import com.campusconnect.app.data.AdminParser;
import com.campusconnect.app.data.AdminRow;
import com.campusconnect.app.data.AdminSection;
import com.campusconnect.app.data.AdminUser;
import com.campusconnect.app.data.Attendance;
import com.campusconnect.app.data.AuditEntry;
import com.campusconnect.app.data.AuditLabels;
import com.campusconnect.app.data.Dashboard;
import com.campusconnect.app.data.DeleteConfirm;
import com.campusconnect.app.data.PageResult;
import com.campusconnect.app.data.RideOverview;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.data.RoleRules;
import com.campusconnect.app.data.Tuple2;
import com.campusconnect.app.data.Tuple3;
import com.campusconnect.app.databinding.AdminPaneAuditBinding;
import com.campusconnect.app.databinding.AdminPaneContentBinding;
import com.campusconnect.app.databinding.AdminPaneDashboardBinding;
import com.campusconnect.app.databinding.AdminPaneHubBinding;
import com.campusconnect.app.databinding.AdminPaneRowsBinding;
import com.campusconnect.app.databinding.AdminPaneUsersBinding;
import com.campusconnect.app.databinding.FragmentAdminBinding;
import com.campusconnect.app.databinding.ItemAdminCardBinding;
import com.campusconnect.app.databinding.ItemAdminHubBinding;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Espace administrateur (ancien AdminScreen) : hub, tableau de bord, listes (annonces, événements, cours, examens, covoiturage),
 * contenus administratifs, utilisateurs et rôles, journal d'audit. Le masquage est un confort d'affichage : le serveur revérifie tout.
 */
public class AdminFragment extends Fragment {
    private static final String KEY_SECTION = "admin_section";   // rememberSaveable { sectionName }
    private static final String KEY_TAB = "admin_content_tab";    // rememberSaveable { tab }

    /** statSpec : (clé, titre, [(clé du champ, libellé)]) */
    private static final String[][] STAT_TITLES = {
            {"users", "Utilisateurs"}, {"announcements", "Annonces"}, {"events", "Événements"}, {"schedule", "Emploi du temps"},
            {"rides", "Covoiturage"}, {"content", "Contenus administratifs"}, {"audit", "Journal d'audit"}};
    private static final String[][][] STAT_FIELDS = {
            {{"total", "Comptes"}, {"admins", "Administrateurs"}},
            {{"total", "Total"}, {"urgent", "Urgentes"}, {"expired", "Expirées"}},
            {{"total", "Total"}, {"upcoming", "À venir"}, {"registrations", "Inscriptions"}},
            {{"courses", "Cours"}, {"exams", "Examens"}},
            {{"total", "Trajets"}, {"open", "Ouverts"}, {"full", "Complets"}, {"completed", "Terminés"}, {"cancelled", "Annulés"}, {"pendingRequests", "Demandes en attente"}},
            {{"faq", "Questions"}, {"services", "Services"}, {"categories", "Catégories"}},
            {{"total", "Entrées"}, {"last7Days", "7 derniers jours"}}};
    private static final String[] CONTENT_KINDS = {"faq", "adminService", "category"};

    private FragmentAdminBinding binding;
    private AdminPaneHubBinding hub;
    private AdminPaneDashboardBinding dash;
    private AdminPaneRowsBinding rowsP;
    private AdminPaneUsersBinding usersP;
    private AdminPaneAuditBinding auditP;
    private AdminPaneContentBinding contentP;
    private AdminViewModel vm;
    private ProfileViewModel profileVm;
    private AuthViewModel authVm;
    private OnBackPressedCallback backCallback;

    private AdminSection section = null;                 // null = hub
    // État par section (remember(section) : remis à zéro à chaque changement de section)
    private String query = "";
    private String badge = null;
    private int page = 0;
    private int contentTab = 0;
    private String cQuery = "";
    private int cPage = 0;
    private boolean suppressWatchers = false;
    private Dialog confirmDialog, formDialog, attendanceDialog, rideDialog;
    private Object shownAttendance, shownRide;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentAdminBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "admin", AdminViewModel.class);
        profileVm = SessionViewModels.get(this, "profile", ProfileViewModel.class);
        authVm = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);
        hub = binding.paneHub; dash = binding.paneDashboard; rowsP = binding.paneRows;
        usersP = binding.paneUsers; auditP = binding.paneAudit; contentP = binding.paneContent;

        if (state != null) {
            String n = state.getString(KEY_SECTION);
            if (n != null) for (AdminSection s : AdminSection.values()) if (s.name().equals(n)) section = s;
            contentTab = state.getInt(KEY_TAB, 0);
        }

        backCallback = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() { setSection(null); }       // BackHandler(enabled = section != null)
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), backCallback);

        binding.back.setOnClickListener(v -> { if (section != null) setSection(null); else Routes.back(v); });
        binding.deniedBack.setOnClickListener(v -> Routes.back(v));

        // Hub : une carte par section
        for (AdminSection s : AdminSection.values()) {
            ItemAdminHubBinding h = ItemAdminHubBinding.inflate(getLayoutInflater(), hub.list, false);
            h.label.setText(getString(R.string.admin_hub_item_fmt, s.getEmoji(), s.getTitle()));
            h.card.setOnClickListener(v -> setSection(s));
            hub.list.addView(h.getRoot());
        }

        // Tableau de bord
        dash.refresh.setOnClickListener(v -> vm.loadDashboard());

        // Listes : recherche (50 → 60 caractères max) + pagination
        rowsP.query.setFilters(new InputFilter[] {new InputFilter.LengthFilter(60)});
        rowsP.query.addTextChangedListener(watcher(s -> { query = s; page = 0; render(); }));
        rowsP.prev.setOnClickListener(v -> { page = currentRowsPage() - 1; render(); });
        rowsP.next.setOnClickListener(v -> { page = currentRowsPage() + 1; render(); });

        // Utilisateurs
        usersP.search.setFilters(new InputFilter[] {new InputFilter.LengthFilter(60)});
        usersP.ok.setOnClickListener(v -> vm.searchUsers(text(usersP.search)));
        usersP.more.setOnClickListener(v -> vm.loadMoreUsers());

        // Audit
        auditP.more.setOnClickListener(v -> vm.loadAudit(false));

        // Contenus
        int[] tabTitles = {R.string.admin_tab_faq, R.string.admin_tab_services, R.string.admin_tab_categories};
        for (int t : tabTitles) contentP.tabs.addTab(contentP.tabs.newTab().setText(t));
        TabLayout.Tab sel = contentP.tabs.getTabAt(contentTab);
        if (sel != null) sel.select();
        contentP.tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab t) {
                if (t.getPosition() == contentTab) return;
                contentTab = t.getPosition();
                resetContentState();
                vm.observeContent(CONTENT_KINDS[contentTab]);     // LaunchedEffect(kind)
                render();
            }
            @Override public void onTabUnselected(TabLayout.Tab t) { }
            @Override public void onTabReselected(TabLayout.Tab t) { }
        });
        contentP.query.setFilters(new InputFilter[] {new InputFilter.LengthFilter(60)});
        contentP.query.addTextChangedListener(watcher(s -> { cQuery = s; cPage = 0; render(); }));
        contentP.add.setOnClickListener(v -> showContentForm(null));
        contentP.prev.setOnClickListener(v -> { cPage = currentContentPage() - 1; render(); });
        contentP.next.setOnClickListener(v -> { cPage = currentContentPage() + 1; render(); });

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getMessage().observe(owner, msg -> {              // snackbar.showSnackbar(msg); vm.consumeMessage()
            if (msg != null) { Snackbar.make(binding.getRoot(), msg, Snackbar.LENGTH_SHORT).show(); vm.consumeMessage(); }
        });
        Observer<Object> any = x -> render();
        vm.getDashboard().observe(owner, any::onChanged);
        vm.isDashboardLoading().observe(owner, any::onChanged);
        vm.getDashboardError().observe(owner, any::onChanged);
        vm.getRows().observe(owner, any::onChanged);
        vm.isRowsLoading().observe(owner, any::onChanged);
        vm.getRowsError().observe(owner, any::onChanged);
        vm.isBusy().observe(owner, any::onChanged);
        vm.getAttendance().observe(owner, any::onChanged);
        vm.getRideOverview().observe(owner, any::onChanged);
        vm.getUsers().observe(owner, any::onChanged);
        vm.isUsersLoading().observe(owner, any::onChanged);
        vm.getUsersError().observe(owner, any::onChanged);
        vm.getUsersNext().observe(owner, any::onChanged);
        vm.getAudit().observe(owner, any::onChanged);
        vm.isAuditLoading().observe(owner, any::onChanged);
        vm.getAuditError().observe(owner, any::onChanged);
        vm.getAuditMore().observe(owner, any::onChanged);
        profileVm.getRole().observe(owner, any::onChanged);

        if (canEnter() && section != null) enterCurrent();    // les effets sont relancés après recréation de la vue
        render();
    }

    // ------------------------------------------------------------------ navigation interne

    private boolean canEnter() { return AdminAccess.canEnter(currentRole()); }

    private Role currentRole() {
        Role r = profileVm.getRole().getValue();
        return r == null ? Role.ETUDIANT : r;                  // observeAsState(Role.ETUDIANT)
    }

    private static boolean isRowsSection(@Nullable AdminSection s) {
        return s != null && s != AdminSection.DASHBOARD && s != AdminSection.USERS && s != AdminSection.AUDIT && s != AdminSection.CONTENT;
    }

    private void setSection(@Nullable AdminSection s) {
        leaveCurrent();
        section = s;
        query = ""; badge = null; page = 0;
        resetContentState();
        suppressWatchers = true;
        rowsP.query.setText("");
        usersP.search.setText("");
        suppressWatchers = false;
        enterCurrent();
        render();
    }

    private void resetContentState() {
        cQuery = ""; cPage = 0;
        dismissForm();
        dismissQuiet(confirmDialog); confirmDialog = null;
        suppressWatchers = true;
        if (contentP != null) contentP.query.setText("");
        suppressWatchers = false;
    }

    /** LaunchedEffect de chaque section. */
    private void enterCurrent() {
        if (section == null) return;
        switch (section) {
            case DASHBOARD: vm.loadDashboard(); break;
            case USERS: vm.searchUsers(""); break;
            case AUDIT: vm.loadAudit(true); break;
            case CONTENT: vm.observeContent(CONTENT_KINDS[contentTab]); break;
            default: vm.observe(section); break;
        }
    }

    /** DisposableEffect : arrêt des écoutes et fermeture des boîtes de dialogue de la section. */
    private void leaveCurrent() {
        if (isRowsSection(section) || section == AdminSection.CONTENT) vm.stopObserving();
        dismissQuiet(confirmDialog); confirmDialog = null;
        dismissForm();
        dismissQuiet(attendanceDialog); attendanceDialog = null; shownAttendance = null;
        dismissQuiet(rideDialog); rideDialog = null; shownRide = null;
    }

    // ------------------------------------------------------------------ rendu

    private void render() {
        if (binding == null) return;
        boolean allowed = canEnter();
        binding.denied.setVisibility(allowed ? View.GONE : View.VISIBLE);
        binding.main.setVisibility(allowed ? View.VISIBLE : View.GONE);
        backCallback.setEnabled(allowed && section != null);
        if (!allowed) return;

        binding.title.setText(section != null ? section.getTitle() : getString(R.string.admin_title));
        hub.getRoot().setVisibility(section == null ? View.VISIBLE : View.GONE);
        dash.getRoot().setVisibility(section == AdminSection.DASHBOARD ? View.VISIBLE : View.GONE);
        rowsP.getRoot().setVisibility(isRowsSection(section) ? View.VISIBLE : View.GONE);
        usersP.getRoot().setVisibility(section == AdminSection.USERS ? View.VISIBLE : View.GONE);
        auditP.getRoot().setVisibility(section == AdminSection.AUDIT ? View.VISIBLE : View.GONE);
        contentP.getRoot().setVisibility(section == AdminSection.CONTENT ? View.VISIBLE : View.GONE);

        if (section == AdminSection.DASHBOARD) renderDashboard();
        else if (isRowsSection(section)) renderRows();
        else if (section == AdminSection.USERS) renderUsers();
        else if (section == AdminSection.AUDIT) renderAudit();
        else if (section == AdminSection.CONTENT) renderContent();
        syncDetailDialogs();
    }

    private void renderDashboard() {
        Dashboard d = vm.getDashboard().getValue();
        boolean loading = bool(vm.isDashboardLoading().getValue());
        String error = vm.getDashboardError().getValue();
        dash.refresh.setEnabled(!loading);
        dash.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        Long at = d == null ? null : d.getGeneratedAtMs();
        dash.computedAt.setVisibility(at != null ? View.VISIBLE : View.GONE);
        if (at != null) dash.computedAt.setText(getString(R.string.admin_computed_at_fmt, new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date(at))));
        dash.error.setVisibility(error != null ? View.VISIBLE : View.GONE);
        dash.error.setText(error == null ? "" : error);
        dash.empty.setVisibility(d == null && !loading && error == null ? View.VISIBLE : View.GONE);
        dash.note.setVisibility(d != null ? View.VISIBLE : View.GONE);
        dash.cards.removeAllViews();
        if (d == null) return;
        for (int i = 0; i < STAT_TITLES.length; i++) {
            String key = STAT_TITLES[i][0];
            LinearLayout body = newCard(dash.cards, false);
            addText(body, STAT_TITLES[i][1], R.style.TextAppearance_Campus_TitleSmall, onSurface());
            Map<String, Long> sec = d.getSections().get(key);
            if (d.getUnavailable().contains(key) || sec == null) {
                addText(body, getString(R.string.admin_unavailable), R.style.TextAppearance_Campus_BodyLarge, error());
            } else {
                for (String[] f : STAT_FIELDS[i]) addStat(body, f[1], AdminParser.format(d.value(key, f[0])));
            }
            if (d.getPartial().contains(key)) addText(body, getString(R.string.admin_partial), R.style.TextAppearance_Campus_BodySmall, onSurface());
        }
    }

    private int currentRowsPage() {
        return AdminList.page(AdminList.filter(nz(vm.getRows().getValue()), query, badge), page).getPage();
    }

    private void renderRows() {
        List<AdminRow> rows = nz(vm.getRows().getValue());
        boolean loading = bool(vm.isRowsLoading().getValue());
        String error = vm.getRowsError().getValue();
        boolean busy = bool(vm.isBusy().getValue());
        List<AdminRow> filtered = AdminList.filter(rows, query, badge);
        PageResult<AdminRow> pg = AdminList.page(filtered, page);

        Uri manage = manageRoute(section);
        rowsP.manage.setVisibility(manage != null ? View.VISIBLE : View.GONE);
        rowsP.manage.setOnClickListener(v -> { if (manage != null) Routes.go(v, manage); });

        rowsP.badges.removeAllViews();
        for (String label : AdminList.badges(rows)) {
            Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setText(label);
            chip.setCheckable(true);
            chip.setChecked(label.equals(badge));
            chip.setOnClickListener(v -> { badge = label.equals(badge) ? null : label; page = 0; render(); });
            rowsP.badges.addView(chip);
        }

        rowsP.loading.setVisibility(loading ? View.VISIBLE : View.GONE);
        rowsP.error.setVisibility(!loading && error != null ? View.VISIBLE : View.GONE);
        rowsP.error.setText(error == null ? "" : error);
        boolean showList = !loading && error == null;
        rowsP.scroll.setVisibility(showList ? View.VISIBLE : View.GONE);
        rowsP.list.removeAllViews();
        if (showList) {
            if (pg.getItems().isEmpty()) {
                addText(rowsP.list, getString(rows.isEmpty() ? R.string.admin_none_items : R.string.admin_none_results),
                        R.style.TextAppearance_Campus_BodyLarge, onSurface());
            }
            for (AdminRow r : pg.getItems()) {
                LinearLayout body = newCard(rowsP.list, false);
                addText(body, blank(r.getTitle()) ? r.getId() : r.getTitle(), R.style.TextAppearance_Campus_TitleSmall, onSurface());
                if (!blank(r.getSubtitle())) addText(body, r.getSubtitle(), R.style.TextAppearance_Campus_BodySmall, onSurface());
                if (!blank(r.getBadge())) addText(body, r.getBadge(), R.style.TextAppearance_Campus_LabelMedium, primary());
                LinearLayout actions = actionRow(body);
                if (section == AdminSection.EVENTS) actions.addView(outlined(R.string.admin_attendance_btn, !busy, v -> vm.openAttendance(r.getId(), r.getTitle())));
                if (section == AdminSection.RIDES) actions.addView(outlined(R.string.admin_requests_btn, !busy, v -> vm.openRide(r.getId())));
                if (section.getDeletable()) actions.addView(outlined(R.string.admin_delete, !busy, v -> confirmDeleteRow(r)));
                if (actions.getChildCount() == 0) body.removeView(actions);
            }
        }
        rowsP.prev.setEnabled(pg.getPage() > 0);
        rowsP.next.setEnabled(pg.getPage() + 1 < pg.getPageCount());
        rowsP.pageInfo.setText(getString(R.string.admin_page_fmt, pg.getPage() + 1, pg.getPageCount(), pg.getTotal()));
    }

    private void confirmDeleteRow(AdminRow r) {
        final AdminSection s = section;
        confirm(getString(R.string.admin_confirm_delete_title), DeleteConfirm.message(s, r.getTitle()), getString(R.string.admin_delete),
                () -> vm.delete(s, r.getId()));
    }

    private void renderUsers() {
        List<AdminUser> users = nz(vm.getUsers().getValue());
        boolean loading = bool(vm.isUsersLoading().getValue());
        String error = vm.getUsersError().getValue();
        String next = vm.getUsersNext().getValue();
        boolean busy = bool(vm.isBusy().getValue());
        String selfValue = authVm.getUid().getValue();
        final String selfUid = selfValue == null ? "" : selfValue;

        usersP.error.setVisibility(error != null ? View.VISIBLE : View.GONE);
        usersP.error.setText(error == null ? "" : error);
        usersP.empty.setVisibility(users.isEmpty() && !loading && error == null ? View.VISIBLE : View.GONE);
        usersP.list.removeAllViews();
        for (AdminUser u : users) {
            LinearLayout body = newCard(usersP.list, false);
            addText(body, blank(u.getName()) ? u.getEmail() : u.getName(), R.style.TextAppearance_Campus_TitleSmall, onSurface());
            addText(body, u.getEmail() + (blank(u.getFiliere()) ? "" : getString(R.string.admin_user_filiere_fmt, u.getFiliere())),
                    R.style.TextAppearance_Campus_BodySmall, onSurface());
            addText(body, getString(u.getRole() == Role.ADMIN ? R.string.admin_role_admin : R.string.admin_role_student),
                    R.style.TextAppearance_Campus_LabelMedium, primary());
            final Role nextRole = u.getRole() == Role.ADMIN ? Role.ETUDIANT : Role.ADMIN;
            String problem = RoleRules.validate(selfUid, u.getUid(), nextRole, u.getRole());
            MaterialButton roleBtn = outlined(nextRole == Role.ADMIN ? R.string.admin_grant : R.string.admin_revoke, !busy && problem == null,
                    v -> confirmRole(u, nextRole));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            body.addView(roleBtn, lp);
            if (problem != null && u.getUid().equals(selfUid)) addText(body, problem, R.style.TextAppearance_Campus_BodySmall, onSurface());
        }
        usersP.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        usersP.more.setVisibility(!loading && next != null ? View.VISIBLE : View.GONE);
    }

    private void confirmRole(AdminUser u, Role role) {
        String name = blank(u.getName()) ? u.getEmail() : u.getName();
        confirm(getString(R.string.admin_role_dialog_title), RoleRules.confirmation(name, role), getString(R.string.admin_confirm),
                () -> vm.setRole(u, role));
    }

    private void renderAudit() {
        List<AuditEntry> audit = nz(vm.getAudit().getValue());
        boolean loading = bool(vm.isAuditLoading().getValue());
        String error = vm.getAuditError().getValue();
        boolean more = bool(vm.getAuditMore().getValue());
        SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE);
        auditP.error.setVisibility(error != null ? View.VISIBLE : View.GONE);
        auditP.error.setText(error == null ? "" : error);
        auditP.empty.setVisibility(audit.isEmpty() && !loading && error == null ? View.VISIBLE : View.GONE);
        auditP.list.removeAllViews();
        for (AuditEntry e : audit) {
            LinearLayout body = newCard(auditP.list, false);
            addText(body, AuditLabels.describe(e.getAction()), R.style.TextAppearance_Campus_TitleSmall, onSurface());
            addText(body, getString(R.string.admin_audit_who_fmt, fmt.format(new Date(e.getAtMs())), take(e.getActorUid(), 8)),
                    R.style.TextAppearance_Campus_BodySmall, onSurface());
            addText(body, getString(R.string.admin_audit_target_fmt, e.getTargetType(), take(e.getTargetId(), 24)),
                    R.style.TextAppearance_Campus_BodySmall, onSurface());
            String detail = AuditLabels.detail(e.getDetails());
            if (!blank(detail)) addText(body, detail, R.style.TextAppearance_Campus_LabelMedium, onSurface());
        }
        auditP.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        auditP.more.setVisibility(!loading && more ? View.VISIBLE : View.GONE);
    }

    private int currentContentPage() {
        return AdminList.page(AdminList.filter(nz(vm.getRows().getValue()), cQuery, null), cPage).getPage();
    }

    private void renderContent() {
        final String kind = CONTENT_KINDS[contentTab];
        List<AdminRow> rows = nz(vm.getRows().getValue());
        boolean loading = bool(vm.isRowsLoading().getValue());
        String error = vm.getRowsError().getValue();
        boolean busy = bool(vm.isBusy().getValue());
        PageResult<AdminRow> pg = AdminList.page(AdminList.filter(rows, cQuery, null), cPage);

        contentP.loading.setVisibility(loading ? View.VISIBLE : View.GONE);
        contentP.error.setVisibility(!loading && error != null ? View.VISIBLE : View.GONE);
        contentP.error.setText(error == null ? "" : error);
        boolean showList = !loading && error == null;
        contentP.scroll.setVisibility(showList ? View.VISIBLE : View.GONE);
        contentP.list.removeAllViews();
        if (showList) {
            if (pg.getItems().isEmpty()) {
                addText(contentP.list, getString(rows.isEmpty() ? R.string.admin_content_none : R.string.admin_content_no_result),
                        R.style.TextAppearance_Campus_BodyLarge, onSurface());
            }
            for (AdminRow r : pg.getItems()) {
                LinearLayout body = newCard(contentP.list, false);
                addText(body, blank(r.getTitle()) ? r.getId() : r.getTitle(), R.style.TextAppearance_Campus_TitleSmall, onSurface());
                if (!blank(r.getSubtitle())) addText(body, r.getSubtitle(), R.style.TextAppearance_Campus_BodySmall, onSurface());
                LinearLayout actions = actionRow(body);
                actions.addView(outlined(R.string.admin_edit, !busy, v -> showContentForm(r)));
                actions.addView(outlined(R.string.admin_delete, !busy, v -> confirm(getString(R.string.admin_confirm_delete_title),
                        getString(R.string.admin_content_delete_fmt, take(r.getTitle(), 60)), getString(R.string.admin_delete),
                        () -> vm.deleteContent(collectionOf(kind), r.getId()))));
            }
        }
        contentP.prev.setEnabled(pg.getPage() > 0);
        contentP.next.setEnabled(pg.getPage() + 1 < pg.getPageCount());
        contentP.pageInfo.setText(getString(R.string.admin_page_fmt, pg.getPage() + 1, pg.getPageCount(), pg.getTotal()));
    }

    private static String collectionOf(String kind) {
        switch (kind) {
            case "faq": return "faq";
            case "adminService": return "adminServices";
            default: return "faqCategories";
        }
    }

    // ------------------------------------------------------------------ dialogues

    private void confirm(String title, String message, String confirmLabel, Runnable onConfirm) {
        dismissQuiet(confirmDialog);
        confirmDialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title).setMessage(message)
                .setPositiveButton(confirmLabel, (d, w) -> onConfirm.run())
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** AlertDialog « Présences » / « Demandes » : affichés tant que le ViewModel détient le détail ; fermeture = clearDetails(). */
    private void syncDetailDialogs() {
        Tuple2<String, Attendance> att = isRowsSection(section) ? vm.getAttendance().getValue() : null;
        RideOverview ride = isRowsSection(section) ? vm.getRideOverview().getValue() : null;
        if (att == null) { dismissQuiet(attendanceDialog); attendanceDialog = null; shownAttendance = null; }
        else if (att != shownAttendance) {
            dismissQuiet(attendanceDialog);
            shownAttendance = att;
            Attendance a = att.getSecond();
            LinearLayout col = column();
            addText(col, getString(R.string.admin_att_registered_fmt, a.getRegistered()), R.style.TextAppearance_Campus_BodyLarge, onSurface());
            addText(col, getString(R.string.admin_att_attended_fmt, a.getAttended()), R.style.TextAppearance_Campus_BodyLarge, onSurface());
            addText(col, getString(R.string.admin_att_pending_fmt, Math.max(0L, a.getRegistered() - a.getAttended())), R.style.TextAppearance_Campus_BodyLarge, onSurface());
            addText(col, getString(R.string.admin_att_cancelled_fmt, a.getCancelled()), R.style.TextAppearance_Campus_BodyLarge, onSurface());
            addText(col, getString(R.string.admin_att_rate_fmt, AdminParser.percent(a.getRate())), R.style.TextAppearance_Campus_BodyLarge, onSurface());
            if (a.getPartial()) addText(col, getString(R.string.admin_att_partial), R.style.TextAppearance_Campus_BodySmall, onSurface());
            attendanceDialog = detailDialog(getString(R.string.admin_attendance_title_fmt, att.getFirst()), col, false);
        }
        if (ride == null) { dismissQuiet(rideDialog); rideDialog = null; shownRide = null; }
        else if (ride != shownRide) {
            dismissQuiet(rideDialog);
            shownRide = ride;
            LinearLayout col = column();
            addText(col, getString(R.string.admin_ride_status_fmt, ride.getStatus()), R.style.TextAppearance_Campus_BodyLarge, onSurface());
            addText(col, getString(R.string.admin_ride_privacy), R.style.TextAppearance_Campus_BodySmall, onSurface());
            if (ride.getRequests().isEmpty()) addText(col, getString(R.string.admin_ride_no_requests), R.style.TextAppearance_Campus_BodyLarge, onSurface());
            for (Tuple3<String, String, Long> r : ride.getRequests()) {
                String line = getString(R.string.admin_ride_request_fmt, r.getFirst(), r.getSecond());
                if (r.getThird() != null) line += getString(R.string.admin_ride_request_at_fmt,
                        new SimpleDateFormat("dd/MM HH:mm", Locale.FRANCE).format(new Date(r.getThird())));
                addText(col, line, R.style.TextAppearance_Campus_BodyLarge, onSurface());
            }
            rideDialog = detailDialog(ride.getTitle(), col, true);
        }
    }

    private Dialog detailDialog(String title, LinearLayout content, boolean scroll) {
        View body = content;
        if (scroll) { ScrollView sv = new ScrollView(requireContext()); sv.addView(content); body = sv; }
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title).setView(body)
                .setPositiveButton(R.string.action_close, (x, w) -> vm.clearDetails())
                .setOnCancelListener(x -> vm.clearDetails())
                .create();
        d.show();
        return d;
    }

    /** Formulaire d'ajout / modification d'un contenu administratif (ancien ContentForm). row == null : création. */
    private void showContentForm(@Nullable AdminRow row) {
        final String kind = CONTENT_KINDS[contentTab];
        final boolean editing = row != null;
        int[] labelIds;
        switch (kind) {
            case "faq": labelIds = new int[] {R.string.admin_f_faq_question, R.string.admin_f_faq_answer, R.string.admin_f_faq_topic}; break;
            case "adminService": labelIds = new int[] {R.string.admin_f_srv_name, R.string.admin_f_srv_name_ar, R.string.admin_f_srv_email,
                    R.string.admin_f_srv_phone, R.string.admin_f_srv_hours, R.string.admin_f_srv_location, R.string.admin_f_srv_topics}; break;
            default: labelIds = new int[] {R.string.admin_f_cat_name, R.string.admin_f_cat_order}; break;
        }
        Context ctx = requireContext();
        LinearLayout col = column();
        col.setPadding(dp(24), dp(8), dp(24), 0);
        final List<TextInputEditText> fields = new ArrayList<>();
        for (int i = 0; i < labelIds.length; i++) {
            TextInputLayout layout = new TextInputLayout(ctx, null, com.google.android.material.R.attr.textInputOutlinedStyle);
            layout.setHint(getString(labelIds[i]));
            TextInputEditText edit = new TextInputEditText(layout.getContext());
            edit.setFilters(new InputFilter[] {new InputFilter.LengthFilter("faq".equals(kind) && i == 1 ? 2000 : 300)});
            if (i == 0 && editing) edit.setText(row.getTitle());          // a = row?.title
            layout.addView(edit, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(4);
            col.addView(layout, lp);
            fields.add(edit);
        }
        if (editing && "adminService".equals(kind)) addText(col, getString(R.string.admin_form_keep_service), R.style.TextAppearance_Campus_BodySmall, onSurface());
        if (editing && "faq".equals(kind)) addText(col, getString(R.string.admin_form_keep_faq), R.style.TextAppearance_Campus_BodySmall, onSurface());

        ScrollView sv = new ScrollView(ctx);
        sv.addView(col);
        dismissForm();
        final AlertDialog dialog = new MaterialAlertDialogBuilder(ctx)
                .setTitle(editing ? R.string.admin_form_edit : R.string.admin_form_add)
                .setView(sv)
                .setPositiveButton(R.string.admin_form_save, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        formDialog = dialog;
        dialog.show();
        final Runnable refresh = () -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setEnabled(!bool(vm.isBusy().getValue()) && !blank(text(fields.get(0))));   // enabled = !busy && a.isNotBlank()
        Observer<Boolean> busyObserver = busyNow -> refresh.run();
        vm.isBusy().observe(getViewLifecycleOwner(), busyObserver);
        dialog.setOnDismissListener(d -> {
            vm.isBusy().removeObserver(busyObserver);
            if (formDialog == dialog) formDialog = null;
        });
        fields.get(0).addTextChangedListener(watcherAlways(s -> refresh.run()));
        refresh.run();
        // Le bouton « Enregistrer » ne ferme pas seul : fermeture à la fin de l'enregistrement (vm.save(..) { onDismiss() })
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Map<String, Object> data = new LinkedHashMap<>();
            String a = text(fields.get(0));
            switch (kind) {
                case "faq":
                    data.put("question", a);
                    data.put("answer", text(fields.get(1)));
                    data.put("topic", blank(text(fields.get(2))) ? null : text(fields.get(2)));
                    break;
                case "adminService": {
                    data.put("name", a);
                    data.put("nameAr", text(fields.get(1)));
                    data.put("email", text(fields.get(2)));
                    data.put("phone", text(fields.get(3)));
                    data.put("hours", text(fields.get(4)));
                    data.put("location", text(fields.get(5)));
                    List<String> topics = new ArrayList<>();
                    for (String t : text(fields.get(6)).split(",")) if (!t.trim().isEmpty()) topics.add(t.trim());
                    data.put("topics", topics);
                    break;
                }
                default: {
                    data.put("name", a);
                    int order = 0;
                    try { order = Integer.parseInt(text(fields.get(1)).trim()); } catch (NumberFormatException ignored) { }   // toIntOrNull() ?: 0
                    data.put("order", order);
                    break;
                }
            }
            vm.save(kind, editing ? row.getId() : null, data, dialog::dismiss);
        });
    }

    // ------------------------------------------------------------------ utilitaires de vue

    private interface TextConsumer { void accept(String s); }

    private TextWatcher watcher(TextConsumer c) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable e) { if (!suppressWatchers) c.accept(e.toString()); }
        };
    }

    private static TextWatcher watcherAlways(TextConsumer c) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable e) { c.accept(e.toString()); }
        };
    }

    /** Ajoute une carte (Card + Column padding 12 dp / espacement 2 dp) au conteneur et renvoie son corps. */
    private LinearLayout newCard(ViewGroup parent, boolean unused) {
        ItemAdminCardBinding c = ItemAdminCardBinding.inflate(getLayoutInflater(), parent, false);
        parent.addView(c.getRoot());
        return c.body;
    }

    private LinearLayout column() {
        LinearLayout col = new LinearLayout(requireContext());
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(24), dp(8), dp(24), 0);
        return col;
    }

    private LinearLayout actionRow(LinearLayout body) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setDividerDrawable(androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.space_h8dp));
        row.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        body.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void addText(ViewGroup parent, String s, @StyleRes int appearance, int color) {
        TextView tv = new TextView(requireContext());
        tv.setTextAppearance(appearance);
        tv.setTextColor(color);
        tv.setText(s);
        parent.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** Ligne de statistique : libellé à gauche, valeur en gras vert EMSI à droite (même texte qu'avant : « libellé : valeur »). */
    private void addStat(ViewGroup parent, String label, String value) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setContentDescription(getString(R.string.admin_stat_line_fmt, label, value));
        row.setPadding(0, dp(4), 0, dp(4));
        TextView l = new TextView(requireContext());
        l.setTextAppearance(R.style.TextAppearance_Campus_BodyLarge);
        l.setTextColor(onSurface());
        l.setText(label);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = new TextView(requireContext());
        v.setTextAppearance(R.style.TextAppearance_Campus_TitleMedium);
        v.setTextColor(primary());
        v.setText(value);
        row.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private MaterialButton outlined(int labelRes, boolean enabled, View.OnClickListener l) {
        MaterialButton btn = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btn.setText(labelRes);
        btn.setEnabled(enabled);
        btn.setOnClickListener(l);
        return btn;
    }

    private int onSurface() { return MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorOnSurface); }
    private int primary() { return MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorPrimary); }
    private int error() { return MaterialColors.getColor(binding.getRoot(), androidx.appcompat.R.attr.colorError); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Nullable
    private static Uri manageRoute(@Nullable AdminSection s) {
        if (s == null) return null;
        switch (s) {
            case ANNOUNCEMENTS: return Routes.announcements();
            case EVENTS: return Routes.events();
            case COURSES:
            case EXAMS: return Routes.schedule();
            default: return null;
        }
    }

    /** Ferme le formulaire en laissant son OnDismissListener retirer l'observateur de « busy ». */
    private void dismissForm() {
        Dialog d = formDialog;
        formDialog = null;
        if (d != null) d.dismiss();
    }

    private static void dismissQuiet(@Nullable Dialog d) {
        if (d == null) return;
        d.setOnDismissListener(null);
        d.setOnCancelListener(null);
        d.dismiss();
    }

    private static String text(TextView v) { return v.getText() == null ? "" : v.getText().toString(); }
    private static boolean blank(@Nullable String s) { return s == null || s.trim().isEmpty(); }
    private static boolean bool(@Nullable Boolean b) { return b != null && b; }
    private static String take(String s, int n) { return s.length() <= n ? s : s.substring(0, n); }
    private static <T> List<T> nz(@Nullable List<T> l) { return l == null ? Collections.<T>emptyList() : l; }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (section != null) out.putString(KEY_SECTION, section.name());
        out.putInt(KEY_TAB, contentTab);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        leaveCurrent();                       // onDispose { vm.stopObserving() }
        binding = null; hub = null; dash = null; rowsP = null; usersP = null; auditP = null; contentP = null;
    }
}
