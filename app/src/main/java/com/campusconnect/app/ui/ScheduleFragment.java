package com.campusconnect.app.ui;

import android.app.Dialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StyleRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Course;
import com.campusconnect.app.data.CourseForm;
import com.campusconnect.app.data.ExamEntry;
import com.campusconnect.app.data.ExamForm;
import com.campusconnect.app.data.ExamItem;
import com.campusconnect.app.data.Permission;
import com.campusconnect.app.data.Permissions;
import com.campusconnect.app.data.ReminderPlanner;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.data.ScheduleEngine;
import com.campusconnect.app.data.ScheduleFilter;
import com.campusconnect.app.data.ScheduleItem;
import com.campusconnect.app.data.ScheduleValidator;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.data.Tuple2;
import com.campusconnect.app.data.Weekday;
import com.campusconnect.app.databinding.FragmentScheduleBinding;
import com.campusconnect.app.databinding.ItemScheduleCourseBinding;
import com.campusconnect.app.databinding.ItemScheduleDateNavBinding;
import com.campusconnect.app.databinding.ItemScheduleDayExamsBinding;
import com.campusconnect.app.databinding.ItemScheduleEmptyBinding;
import com.campusconnect.app.databinding.ItemScheduleErrorBinding;
import com.campusconnect.app.databinding.ItemScheduleExamBinding;
import com.campusconnect.app.databinding.ItemScheduleInvalidBinding;
import com.campusconnect.app.databinding.ItemScheduleInvalidRowBinding;
import com.campusconnect.app.databinding.ItemScheduleLoadingBinding;
import com.campusconnect.app.databinding.ItemScheduleTextBinding;
import com.campusconnect.app.schedule.ReminderPrefs;
import com.campusconnect.app.schedule.ReminderScheduler;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Emploi du temps : filtres, rappels locaux, vues Jour / Semaine / Examens, administration (ancien ScheduleScreen.kt). */
public class ScheduleFragment extends Fragment {
    private static final DateTimeFormatter FULL_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE);
    private static final DateTimeFormatter SHORT_FMT = DateTimeFormatter.ofPattern("dd/MM", Locale.FRANCE);
    private static final int[] LEAD_CHOICES = {10, 15, 30, 60};

    /** Cible de la confirmation de suppression (≈ sealed interface DeleteTarget). */
    private static final class DeleteTarget {
        final boolean isCourse;
        final String id;
        final String label;
        DeleteTarget(boolean isCourse, String id, String label) { this.isCourse = isCourse; this.id = id; this.label = label; }
    }

    private FragmentScheduleBinding binding;
    private ScheduleViewModel vm;
    private ProfileViewModel profileVm;
    private ReminderPrefs prefs;
    private boolean remindersOn;
    private int lead;
    private boolean showSettings;
    private boolean updatingUi;                 // évite que les TextWatcher / listeners réagissent aux mises à jour programmatiques
    private List<Object> lastReminderKey;       // clés du LaunchedEffect(courses, exams, remindersOn, lead, ready != null)
    private Dialog dialog;                      // courseDialog / examDialog / deleteTarget (un seul à la fois)
    private final List<Chip> leadChips = new ArrayList<>();

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentScheduleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "schedule", ScheduleViewModel.class);
        profileVm = SessionViewModels.get(this, "profile", ProfileViewModel.class);
        prefs = new ReminderPrefs(requireContext().getApplicationContext());
        remindersOn = prefs.getEnabled();
        lead = prefs.getLeadMinutes();
        lastReminderKey = null;

        binding.back.setOnClickListener(v -> Routes.back(v));
        binding.toggleSettings.setOnClickListener(v -> { showSettings = !showSettings; render(); });
        binding.adminOk.setOnClickListener(v -> vm.clearAdminMessage());
        binding.filterReset.setOnClickListener(v -> vm.clearFilter());
        binding.addCourse.setOnClickListener(v -> showCourseDialog(new CourseForm()));
        binding.addExam.setOnClickListener(v -> showExamDialog(new ExamForm()));

        // Filtres (OutlinedTextField) : chaque frappe met à jour le filtre du ViewModel
        binding.filterFiliere.addTextChangedListener(new SimpleWatcher(text -> {
            ScheduleFilter f = currentFilter();
            vm.updateFilter(new ScheduleFilter(text, f.getAnnee(), f.getGroupe()));
        }));
        binding.filterAnnee.addTextChangedListener(new SimpleWatcher(text -> {
            ScheduleFilter f = currentFilter();
            vm.updateFilter(new ScheduleFilter(f.getFiliere(), digitsToInt(text), f.getGroupe()));
        }));
        binding.filterGroupe.addTextChangedListener(new SimpleWatcher(text -> {
            ScheduleFilter f = currentFilter();
            vm.updateFilter(new ScheduleFilter(f.getFiliere(), f.getAnnee(), text));
        }));

        // Rappels : interrupteur + délai (10 / 15 / 30 / 60 min)
        binding.remindersSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (updatingUi) return;
            remindersOn = checked;
            prefs.setEnabled(checked);
            render();
        });
        for (final int m : LEAD_CHOICES) {
            Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setText(getString(R.string.sch_min_fmt, m));
            chip.setCheckable(true);
            chip.setId(View.generateViewId());
            chip.setOnClickListener(v -> {
                lead = m;
                prefs.setLeadMinutes(m);
                render();
            });
            leadChips.add(chip);
            binding.leadChips.addView(chip);
        }

        // Onglets Jour / Semaine / Examens (TabRow)
        for (ScheduleTab t : ScheduleTab.values()) binding.tabs.addTab(binding.tabs.newTab().setText(t.getLabel()));
        binding.tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab t) {
                if (!updatingUi) vm.setTab(ScheduleTab.values()[t.getPosition()]);
            }
            @Override public void onTabUnselected(TabLayout.Tab t) { }
            @Override public void onTabReselected(TabLayout.Tab t) { }
        });

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getFilter().observe(owner, x -> render());
        vm.getState().observe(owner, x -> render());
        vm.getTab().observe(owner, x -> render());
        vm.getSelectedDate().observe(owner, x -> render());
        vm.getAdminMessage().observe(owner, x -> render());
        vm.isBusy().observe(owner, x -> render());
        profileVm.getRole().observe(owner, x -> render());
        render();
    }

    @Override
    public void onDestroyView() {
        if (dialog != null) { dialog.dismiss(); dialog = null; }
        leadChips.clear();
        binding = null;
        super.onDestroyView();
    }

    // ------------------------------------------------------------------------------------------------------------

    private ScheduleFilter currentFilter() {
        ScheduleFilter f = vm.getFilter().getValue();
        return f == null ? new ScheduleFilter() : f;
    }

    private Role currentRole() {
        Role r = profileVm.getRole().getValue();
        return r == null ? Role.ETUDIANT : r;
    }

    /** it.filter(Char::isDigit).take(1).toIntOrNull() ?: 0 */
    private static int digitsToInt(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) if (Character.isDigit(c)) sb.append(c);
        Integer n = Texts.toIntOrNull(Texts.take(sb.toString(), 1));
        return n == null ? 0 : n;
    }

    private String audienceLabel(String filiere, int annee, String group) {
        List<String> parts = new ArrayList<>();
        String f = Texts.trim(filiere);
        if (!f.isEmpty()) parts.add(f);
        if (annee > 0) parts.add(getString(R.string.sch_year_fmt, annee));
        String g = Texts.trim(group);
        if (!g.isEmpty()) parts.add(getString(R.string.sch_group_fmt, g));
        return parts.isEmpty() ? getString(R.string.sch_audience_all) : String.join(" · ", parts);
    }

    private static String ifBlank(String s, String fallback) { return Texts.isBlank(s) ? fallback : s; }

    // ------------------------------------------------------------------------------------------------------------

    private void render() {
        if (binding == null) return;
        Role role = currentRole();
        boolean isAdmin = Permissions.has(role, Permission.MANAGE_EVENTS);   // affichage seulement ; les règles Firestore décident
        ScheduleFilter filter = currentFilter();
        ScheduleState state = vm.getState().getValue();
        if (state == null) state = ScheduleState.Loading.INSTANCE;
        ScheduleTab tab = vm.getTab().getValue();
        if (tab == null) tab = ScheduleTab.DAY;
        String adminMessage = vm.getAdminMessage().getValue();
        ScheduleData ready = state instanceof ScheduleState.Ready ? ((ScheduleState.Ready) state).getData() : null;

        List<Course> courses = ready != null ? ScheduleEngine.filterCourses(ready.getCourses(), filter) : Collections.<Course>emptyList();
        List<ExamEntry> exams = ready != null ? ScheduleEngine.filterExams(ready.getExams(), filter) : Collections.<ExamEntry>emptyList();
        Set<Course> overlaps = ScheduleEngine.overlappingCourses(courses);

        syncReminders(courses, exams, ready != null);

        // --- Parties fixes ---
        binding.toggleSettings.setText(showSettings ? R.string.sch_settings_hide : R.string.sch_settings_show);
        binding.adminCard.setVisibility(adminMessage != null ? View.VISIBLE : View.GONE);
        if (adminMessage != null) binding.adminMessage.setText(adminMessage);
        binding.filterSummary.setText(filter.isEmpty() ? getString(R.string.sch_filter_all)
                : getString(R.string.sch_filter_fmt, audienceLabel(filter.getFiliere(), filter.getAnnee(), filter.getGroupe())));
        binding.filterCard.setVisibility(showSettings ? View.VISIBLE : View.GONE);
        binding.remindersCard.setVisibility(showSettings ? View.VISIBLE : View.GONE);
        updatingUi = true;
        syncText(binding.filterFiliere, filter.getFiliere());
        syncText(binding.filterAnnee, filter.getAnnee() > 0 ? String.valueOf(filter.getAnnee()) : "");
        syncText(binding.filterGroupe, filter.getGroupe());
        if (binding.remindersSwitch.isChecked() != remindersOn) binding.remindersSwitch.setChecked(remindersOn);
        for (int i = 0; i < leadChips.size(); i++) leadChips.get(i).setChecked(lead == LEAD_CHOICES[i]);
        TabLayout.Tab selected = binding.tabs.getTabAt(tab.ordinal());
        if (selected != null && binding.tabs.getSelectedTabPosition() != tab.ordinal()) selected.select();
        updatingUi = false;
        binding.leadRow.setVisibility(remindersOn ? View.VISIBLE : View.GONE);

        // --- Contenu de l'onglet ---
        binding.content.removeAllViews();
        binding.adminActions.setVisibility(ready != null && isAdmin ? View.VISIBLE : View.GONE);
        if (state instanceof ScheduleState.Loading) {
            ItemScheduleLoadingBinding.inflate(getLayoutInflater(), binding.content, true);
        } else if (state instanceof ScheduleState.Error) {
            ItemScheduleErrorBinding e = ItemScheduleErrorBinding.inflate(getLayoutInflater(), binding.content, true);
            e.message.setText(((ScheduleState.Error) state).getMessage());
            e.retry.setOnClickListener(v -> vm.retry());
        } else if (ready != null) {
            renderReady(ready, courses, exams, overlaps, filter, tab, isAdmin);
        }
    }

    private void syncText(com.google.android.material.textfield.TextInputEditText e, String value) {
        String current = e.getText() == null ? "" : e.getText().toString();
        if (!current.equals(value)) {
            e.setText(value);
            e.setSelection(value.length());
        }
    }

    /** LaunchedEffect : rappels locaux reprogrammés quand les données, le filtre ou les réglages changent. */
    private void syncReminders(List<Course> courses, List<ExamEntry> exams, boolean ready) {
        List<Object> key = Arrays.<Object>asList(courses, exams, remindersOn, lead, ready);
        if (key.equals(lastReminderKey)) return;
        lastReminderKey = key;
        if (!ready) return;
        ReminderScheduler scheduler = new ReminderScheduler(requireContext().getApplicationContext());
        if (remindersOn) scheduler.sync(ReminderPlanner.plan(courses, exams, LocalDateTime.now(), lead));
        else scheduler.cancelAll();
    }

    private void renderReady(ScheduleData data, List<Course> courses, List<ExamEntry> exams, Set<Course> overlaps,
                             ScheduleFilter filter, ScheduleTab tab, boolean isAdmin) {
        boolean nothingPublished = data.getCourses().isEmpty() && data.getExams().isEmpty()
                && data.getInvalidCourses().isEmpty() && data.getInvalidExams().isEmpty();

        // Données invalides : signalées, jamais affichées dans la grille
        int invalidCount = data.getInvalidCourses().size() + data.getInvalidExams().size() + data.getSkippedDocs();
        if (invalidCount > 0) addInvalidCard(data, invalidCount, isAdmin);

        if (nothingPublished) {
            addEmpty(getString(R.string.sch_empty_none), getString(isAdmin ? R.string.sch_empty_admin : R.string.sch_empty_student), null);
        } else if (tab == ScheduleTab.DAY) {
            dayView(courses, exams, overlaps, filter, isAdmin);
        } else if (tab == ScheduleTab.WEEK) {
            weekView(courses, exams, overlaps, filter, isAdmin);
        } else {
            examsView(exams, filter, isAdmin);
        }
    }

    private void addInvalidCard(ScheduleData data, int invalidCount, boolean isAdmin) {
        ItemScheduleInvalidBinding card = ItemScheduleInvalidBinding.inflate(getLayoutInflater(), binding.content, true);
        card.summary.setText(getString(R.string.sch_invalid_fmt, invalidCount));
        if (!isAdmin) return;
        card.fixHint.setVisibility(View.VISIBLE);
        for (final ScheduleItem c : data.getInvalidCourses()) {
            ItemScheduleInvalidRowBinding row = ItemScheduleInvalidRowBinding.inflate(getLayoutInflater(), card.rows, true);
            row.label.setText(getString(R.string.sch_invalid_course_fmt, ifBlank(c.getCourse(), getString(R.string.sch_no_subject)),
                    c.getDay(), c.getStart(), c.getEnd()));
            row.fix.setOnClickListener(v -> showCourseDialog(ScheduleValidator.courseToForm(c)));
            row.delete.setOnClickListener(v -> showDeleteDialog(new DeleteTarget(true, c.getId(), ifBlank(c.getCourse(), getString(R.string.sch_course_noname)))));
        }
        for (final ExamItem x : data.getInvalidExams()) {
            ItemScheduleInvalidRowBinding row = ItemScheduleInvalidRowBinding.inflate(getLayoutInflater(), card.rows, true);
            row.label.setText(getString(R.string.sch_invalid_exam_fmt, ifBlank(x.getTitle(), getString(R.string.sch_no_title)), x.getDate()));
            row.fix.setOnClickListener(v -> showExamDialog(ScheduleValidator.examToForm(x)));
            row.delete.setOnClickListener(v -> showDeleteDialog(new DeleteTarget(false, x.getId(), ifBlank(x.getTitle(), getString(R.string.sch_entry_notitle)))));
        }
    }

    // --- Vues ---------------------------------------------------------------------------------------------------

    private void dayView(List<Course> courses, List<ExamEntry> exams, Set<Course> overlaps, ScheduleFilter filter, boolean isAdmin) {
        LocalDate date = vm.getSelectedDate().getValue();
        addDateNav(getString(R.string.sch_day_label_fmt, Weekday.of(date).getLabel(), date.format(FULL_FMT)), -1, 1);
        List<ExamEntry> dayExams = ScheduleEngine.examsOn(exams, date);
        if (!dayExams.isEmpty()) {
            ItemScheduleDayExamsBinding card = ItemScheduleDayExamsBinding.inflate(getLayoutInflater(), binding.content, true);
            for (ExamEntry x : dayExams) {
                TextView line = new TextView(requireContext());
                line.setTextAppearance(R.style.TextAppearance_Campus_BodyLarge);
                line.setTextColor(MaterialColors.getColor(card.getRoot(), com.google.android.material.R.attr.colorOnSurface));
                line.setText(getString(R.string.sch_bullet_fmt, x.getItem().getTitle(), x.timeRange()));
                card.lines.addView(line);
            }
        }
        List<Course> dayCourses = ScheduleEngine.coursesOn(courses, date);
        if (dayCourses.isEmpty()) {
            boolean reset = courses.isEmpty() && !filter.isEmpty();
            addEmpty(getString(courses.isEmpty() ? R.string.sch_no_courses_filters : R.string.sch_no_courses_day),
                    reset ? getString(R.string.sch_widen) : null,
                    reset ? getString(R.string.sch_reset_filters) : null);
        } else {
            for (Course c : dayCourses) addCourseCard(c, overlaps.contains(c), isAdmin);
        }
    }

    private void weekView(List<Course> courses, List<ExamEntry> exams, Set<Course> overlaps, ScheduleFilter filter, boolean isAdmin) {
        List<LocalDate> dates = ScheduleEngine.weekDates(vm.getSelectedDate().getValue());
        LocalDate today = LocalDate.now();
        addDateNav(getString(R.string.sch_week_label_fmt, dates.get(0).format(SHORT_FMT), dates.get(dates.size() - 1).format(FULL_FMT)), -7, 7);
        if (courses.isEmpty()) {
            addEmpty(getString(R.string.sch_no_courses_filters), null, filter.isEmpty() ? null : getString(R.string.sch_reset_filters));
            return;
        }
        for (LocalDate d : dates) {
            List<Course> dayCourses = ScheduleEngine.coursesOn(courses, d);
            List<ExamEntry> dayExams = ScheduleEngine.examsOn(exams, d);
            boolean isToday = d.equals(today);
            String header = getString(R.string.sch_day_label_fmt, Weekday.of(d).getLabel(), d.format(SHORT_FMT))
                    + (isToday ? getString(R.string.sch_today_suffix) : "");
            TextView h = addText(header, R.style.TextAppearance_Campus_TitleSmall);
            h.setTypeface(h.getTypeface(), Typeface.BOLD);
            h.setTextColor(MaterialColors.getColor(h, isToday ? androidx.appcompat.R.attr.colorPrimary : com.google.android.material.R.attr.colorOnSurface));
            if (!dayExams.isEmpty()) {
                List<String> titles = new ArrayList<>();
                for (ExamEntry x : dayExams) titles.add(x.getItem().getTitle());
                addText("📌 " + String.join(" · ", titles), R.style.TextAppearance_Campus_BodySmall);
            }
            if (dayCourses.isEmpty()) addText("—", R.style.TextAppearance_Campus_BodySmall);
            else for (Course c : dayCourses) addCourseCard(c, overlaps.contains(c), isAdmin);
        }
    }

    private void examsView(List<ExamEntry> exams, ScheduleFilter filter, boolean isAdmin) {
        if (exams.isEmpty()) {
            boolean reset = !filter.isEmpty();
            addEmpty(getString(R.string.sch_no_exams), reset ? getString(R.string.sch_follow_filters) : null,
                    reset ? getString(R.string.sch_reset_filters) : null);
            return;
        }
        Tuple2<List<ExamEntry>, List<ExamEntry>> split = ScheduleEngine.splitUpcoming(exams, LocalDate.now());
        List<ExamEntry> upcoming = split.getFirst();
        List<ExamEntry> past = split.getSecond();
        if (!upcoming.isEmpty()) {
            addText(getString(R.string.sch_upcoming), R.style.TextAppearance_Campus_TitleMedium);
            for (ExamEntry x : upcoming) addExamCard(x, isAdmin);
        }
        if (!past.isEmpty()) {
            addText(getString(R.string.sch_past), R.style.TextAppearance_Campus_TitleMedium);
            for (ExamEntry x : past) addExamCard(x, isAdmin);
        }
    }

    // --- Composants ---------------------------------------------------------------------------------------------

    private TextView addText(String text, @StyleRes int appearance) {
        ItemScheduleTextBinding t = ItemScheduleTextBinding.inflate(getLayoutInflater(), binding.content, true);
        t.text.setTextAppearance(appearance);
        t.text.setTextColor(MaterialColors.getColor(t.text, com.google.android.material.R.attr.colorOnSurface));
        t.text.setText(text);
        return t.text;
    }

    /** EmptyCard(title, hint, action) : l'action « Réinitialiser les filtres » efface le filtre. */
    private void addEmpty(String title, @Nullable String hint, @Nullable String actionLabel) {
        ItemScheduleEmptyBinding e = ItemScheduleEmptyBinding.inflate(getLayoutInflater(), binding.content, true);
        e.title.setText(title);
        e.hint.setVisibility(hint != null ? View.VISIBLE : View.GONE);
        if (hint != null) e.hint.setText(hint);
        e.action.setVisibility(actionLabel != null ? View.VISIBLE : View.GONE);
        if (actionLabel != null) {
            e.action.setText(actionLabel);
            e.action.setOnClickListener(v -> vm.clearFilter());
        }
    }

    private void addDateNav(String label, final int prevDays, final int nextDays) {
        ItemScheduleDateNavBinding n = ItemScheduleDateNavBinding.inflate(getLayoutInflater(), binding.content, true);
        n.label.setText(label);
        n.prev.setOnClickListener(v -> vm.shiftDate(prevDays));
        n.next.setOnClickListener(v -> vm.shiftDate(nextDays));
        n.today.setOnClickListener(v -> vm.goToday());
    }

    private void addCourseCard(final Course c, boolean conflict, boolean isAdmin) {
        ScheduleItem item = c.getItem();
        ItemScheduleCourseBinding b = ItemScheduleCourseBinding.inflate(getLayoutInflater(), binding.content, true);
        b.time.setText(c.timeRange());
        b.demo.setVisibility(item.getDemo() ? View.VISIBLE : View.GONE);
        b.title.setText(item.getCourse());
        b.teacher.setText(getString(R.string.sch_teacher_fmt, ifBlank(item.getTeacher(), "—")));
        b.room.setText(getString(R.string.sch_room_fmt, ifBlank(item.getRoom(), "—")));
        b.audience.setText(audienceLabel(item.getFiliere(), item.getAnneeEtude(), item.getGroup()));
        b.conflict.setVisibility(conflict ? View.VISIBLE : View.GONE);
        b.adminRow.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
        b.edit.setOnClickListener(v -> showCourseDialog(ScheduleValidator.courseToForm(item)));
        b.delete.setOnClickListener(v -> showDeleteDialog(new DeleteTarget(true, item.getId(), item.getCourse())));
    }

    private void addExamCard(final ExamEntry x, boolean isAdmin) {
        ExamItem item = x.getItem();
        ItemScheduleExamBinding b = ItemScheduleExamBinding.inflate(getLayoutInflater(), binding.content, true);
        b.kind.setText("EVENEMENT".equals(item.getType()) ? R.string.sch_event_label : R.string.sch_exam_label);
        b.demo.setVisibility(item.getDemo() ? View.VISIBLE : View.GONE);
        b.title.setText(item.getTitle());
        b.when.setText(getString(R.string.sch_exam_when_fmt, Weekday.of(x.getDate()).getLabel(), x.getDate().format(FULL_FMT), x.timeRange()));
        boolean hasRoom = Texts.isNotBlank(item.getRoom());
        b.room.setVisibility(hasRoom ? View.VISIBLE : View.GONE);
        if (hasRoom) b.room.setText(getString(R.string.sch_room_fmt, item.getRoom()));
        boolean hasDescription = Texts.isNotBlank(item.getDescription());
        b.description.setVisibility(hasDescription ? View.VISIBLE : View.GONE);
        if (hasDescription) b.description.setText(item.getDescription());
        b.audience.setText(audienceLabel(item.getFiliere(), item.getAnneeEtude(), item.getGroup()));
        b.adminRow.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
        b.edit.setOnClickListener(v -> showExamDialog(ScheduleValidator.examToForm(item)));
        b.delete.setOnClickListener(v -> showDeleteDialog(new DeleteTarget(false, item.getId(), item.getTitle())));
    }

    // --- Dialogues ----------------------------------------------------------------------------------------------

    private void showCourseDialog(CourseForm initial) {
        if (dialog != null) dialog.dismiss();
        dialog = ScheduleDialogs.showCourse(this, vm, initial, (form, close) -> vm.saveCourse(form, currentRole(), close));
    }

    private void showExamDialog(ExamForm initial) {
        if (dialog != null) dialog.dismiss();
        dialog = ScheduleDialogs.showExam(this, vm, initial, (form, close) -> vm.saveExam(form, currentRole(), close));
    }

    private void showDeleteDialog(final DeleteTarget target) {
        if (dialog != null) dialog.dismiss();
        dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.sch_del_title)
                .setMessage(getString(R.string.sch_del_msg_fmt, target.label))
                .setPositiveButton(R.string.sch_delete, (d, w) -> {
                    if (target.isCourse) vm.deleteCourse(target.id, currentRole());
                    else vm.deleteExam(target.id, currentRole());
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** TextWatcher minimal : ignore les changements programmatiques (render → syncText). */
    private final class SimpleWatcher implements TextWatcher {
        private final java.util.function.Consumer<String> onChange;
        SimpleWatcher(java.util.function.Consumer<String> onChange) { this.onChange = onChange; }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
        @Override public void afterTextChanged(Editable s) {
            if (updatingUi) return;
            onChange.accept(s.toString());
        }
    }
}
