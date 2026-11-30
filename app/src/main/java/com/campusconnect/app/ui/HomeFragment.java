package com.campusconnect.app.ui;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.campusconnect.app.R;
import com.campusconnect.app.data.AdminAccess;
import com.campusconnect.app.data.Announcement;
import com.campusconnect.app.data.AnnouncementEngine;
import com.campusconnect.app.data.JobOpportunity;
import com.campusconnect.app.data.NewsItem;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.databinding.FragmentHomeBinding;
import com.campusconnect.app.databinding.ItemHomeAnnouncementBinding;
import com.campusconnect.app.databinding.ItemHomeJobBinding;
import com.campusconnect.app.databinding.ItemHomeNewsBinding;
import com.campusconnect.app.databinding.ItemHomeQuickActionBinding;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Accueil (ancien HomeScreen.kt) : raccourcis, offres à la une, annonces urgentes/récentes, actualités EMSI. */
public class HomeFragment extends Fragment {
    private FragmentHomeBinding binding;
    private CampusViewModel vm;
    private AuthViewModel authVm;
    private AnnouncementsViewModel announcementsVm;
    private JobsViewModel jobsVm;
    private ProfileViewModel profileVm;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "campus", CampusViewModel.class);
        announcementsVm = SessionViewModels.get(this, "announcements", AnnouncementsViewModel.class);
        jobsVm = SessionViewModels.get(this, "jobs", JobsViewModel.class);
        profileVm = SessionViewModels.get(this, "profile", ProfileViewModel.class);
        authVm = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);

        // En-tête : logo 40 dp, cloche, avatar (initiales de l'uid, comme avant : EmsiAvatar(name = uid.orEmpty(), size = 38.dp))
        float d = getResources().getDisplayMetrics().density;
        ViewGroup.LayoutParams emblem = binding.logo.emblem.getLayoutParams();
        emblem.width = emblem.height = Math.round(40 * d);
        binding.logo.emblem.setLayoutParams(emblem);
        ViewGroup.LayoutParams icon = binding.logo.emblemIcon.getLayoutParams();
        icon.width = icon.height = Math.round(40 * 0.55f * d);
        binding.logo.emblemIcon.setLayoutParams(icon);
        ViewGroup.LayoutParams ini = binding.avatar.initials.getLayoutParams();
        ini.width = ini.height = Math.round(38 * d);
        binding.avatar.initials.setLayoutParams(ini);
        binding.avatar.initials.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 38 * 0.38f);
        binding.avatar.getRoot().setOnClickListener(v -> Routes.go(v, Routes.profile()));
        binding.notifications.setOnClickListener(v -> Routes.go(v, Routes.notifications()));
        binding.brandBadge.text.setText("ÉCOLE MAROCAINE DES SCIENCES DE L'INGÉNIEUR");
        binding.welcomeBody.setAlpha(0.85f);
        EmailVerificationBanner.bind(binding.banner, authVm, getViewLifecycleOwner());

        binding.jobsAll.setOnClickListener(v -> Routes.go(v, Routes.jobs()));
        binding.announcementsAll.setOnClickListener(v -> Routes.go(v, Routes.announcements()));
        binding.newsRetry.setOnClickListener(v -> vm.loadNews());
        binding.emptyAnnouncements.message.setText("Aucune annonce pour le moment.");
        binding.emptyAnnouncements.action.setVisibility(View.GONE);

        vm.getAnnouncements().observe(getViewLifecycleOwner(), x -> render());
        vm.getNews().observe(getViewLifecycleOwner(), x -> render());
        vm.getNewsError().observe(getViewLifecycleOwner(), x -> render());
        authVm.getUid().observe(getViewLifecycleOwner(), x -> render());
        authVm.isEmailVerified().observe(getViewLifecycleOwner(), x -> render());
        // observés pour que getUnreadCount() (calculé à la demande) soit recalculé à chaque changement
        announcementsVm.getItems().observe(getViewLifecycleOwner(), x -> render());
        announcementsVm.getStates().observe(getViewLifecycleOwner(), x -> render());
        jobsVm.getJobs().observe(getViewLifecycleOwner(), x -> render());
        profileVm.getRole().observe(getViewLifecycleOwner(), x -> render());
        render();
    }

    private static int alpha(int color, float a) {
        return ColorUtils.setAlphaComponent(color, Math.round(a * 255));
    }

    private int color(View v, int attr) {
        return MaterialColors.getColor(v, attr);
    }

    private void outline(MaterialCardView card, float a) {
        card.setStrokeColor(alpha(color(card, com.google.android.material.R.attr.colorOutline), a));
    }

    private void render() {
        if (binding == null) return;
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        final int green = requireContext().getColor(R.color.emsi_primary_green);
        float d = getResources().getDisplayMetrics().density;
        long now = System.currentTimeMillis();

        List<Announcement> announcements = vm.getAnnouncements().getValue() == null
                ? Collections.<Announcement>emptyList() : vm.getAnnouncements().getValue();
        List<JobOpportunity> jobs = jobsVm.getJobs().getValue() == null
                ? Collections.<JobOpportunity>emptyList() : jobsVm.getJobs().getValue();
        List<NewsItem> news = vm.getNews().getValue() == null ? Collections.<NewsItem>emptyList() : vm.getNews().getValue();
        String newsError = vm.getNewsError().getValue();
        boolean verified = Boolean.TRUE.equals(authVm.isEmailVerified().getValue());
        Role role = profileVm.getRole().getValue() == null ? Role.ETUDIANT : profileVm.getRole().getValue();

        // Avatar : initiales de l'uid (name.trim().split(" ").take(2) → premières lettres), "EM" par défaut
        String uid = authVm.getUid().getValue() == null ? "" : authVm.getUid().getValue();
        StringBuilder initials = new StringBuilder();
        String[] parts = uid.trim().split(" ");
        for (int i = 0; i < Math.min(2, parts.length); i++) if (!parts[i].isEmpty()) initials.append(parts[i].charAt(0));
        String ini = initials.toString().toUpperCase(Locale.ROOT);
        binding.avatar.initials.setText(ini.trim().isEmpty() ? "EM" : ini);

        binding.banner.getRoot().setVisibility(verified ? View.GONE : View.VISIBLE);

        // Raccourcis
        binding.quickGrid.removeAllViews();
        List<Object[]> actions = new ArrayList<>();
        actions.add(new Object[] { "Emploi du temps", R.drawable.ic_calendar_month, Routes.schedule() });
        actions.add(new Object[] { "Covoiturage", R.drawable.ic_directions_car, Routes.rides() });
        actions.add(new Object[] { "Événements", R.drawable.ic_event, Routes.events() });
        actions.add(new Object[] { "Assistant IA", R.drawable.ic_smart_toy, Routes.assistant() });
        if (AdminAccess.canEnter(role)) actions.add(new Object[] { "Espace Admin", R.drawable.ic_admin_panel_settings, Routes.admin() });
        for (int i = 0; i < actions.size(); i++) {
            final Object[] a = actions.get(i);
            ItemHomeQuickActionBinding q = ItemHomeQuickActionBinding.inflate(inflater, binding.quickGrid, false);
            q.label.setText((String) a[0]);
            q.icon.setImageResource((Integer) a[1]);
            q.card.setCardBackgroundColor(alpha(color(q.card, com.google.android.material.R.attr.colorSurfaceVariant), 0.6f));
            outline(q.card, 0.25f);
            q.card.setOnClickListener(v -> Routes.go(v, (Uri) a[2]));
            GridLayout.LayoutParams lp = (GridLayout.LayoutParams) q.card.getLayoutParams();
            lp.setMargins(0, 0, i % 3 == 2 ? 0 : Math.round(10 * d), Math.round(10 * d));
            q.card.setLayoutParams(lp);
            binding.quickGrid.addView(q.getRoot());
        }

        // Offres à la une (3 premières)
        binding.featuredJobs.removeAllViews();
        int shown = Math.min(3, jobs.size());
        binding.jobsScroll.setVisibility(shown > 0 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < shown; i++) {
            final JobOpportunity job = jobs.get(i);
            ItemHomeJobBinding j = ItemHomeJobBinding.inflate(inflater, binding.featuredJobs, false);
            j.title.setText(job.getTitle());
            j.company.setText(job.getCompany());
            j.location.setText(job.getLocation());
            j.contract.setText(job.getContractType());
            GradientDrawable chip = new GradientDrawable();
            chip.setColor(alpha(green, 0.12f));
            chip.setCornerRadius(6 * d);
            j.contract.setBackground(chip);
            outline(j.card, 0.3f);
            j.card.setOnClickListener(v -> Routes.go(v, Routes.jobDetail(job.getId())));
            binding.featuredJobs.addView(j.getRoot());
        }

        // Annonces
        List<Announcement> urgent = AnnouncementEngine.urgent(announcements, now);
        Set<String> urgentIds = new HashSet<>();
        for (Announcement u : urgent) urgentIds.add(u.getId());
        List<Announcement> latest = new ArrayList<>();
        for (Announcement a : AnnouncementEngine.sortNewestFirst(announcements)) {
            if (!AnnouncementEngine.isExpired(a, now) && !urgentIds.contains(a.getId())) latest.add(a);
            if (latest.size() == 3) break;
        }
        binding.urgentTitle.setVisibility(urgent.isEmpty() ? View.GONE : View.VISIBLE);
        binding.urgentList.removeAllViews();
        for (int i = 0; i < Math.min(3, urgent.size()); i++) {
            final Announcement a = urgent.get(i);
            ItemHomeAnnouncementBinding c = ItemHomeAnnouncementBinding.inflate(inflater, binding.urgentList, false);
            c.title.setText(a.getTitle());
            c.snippet.setText(AnnouncementEngine.snippet(a.getBody(), 100));
            int onErr = color(c.card, com.google.android.material.R.attr.colorOnErrorContainer);
            c.card.setCardBackgroundColor(color(c.card, com.google.android.material.R.attr.colorErrorContainer));
            c.card.setStrokeWidth(0);
            c.title.setTextColor(onErr);
            c.snippet.setTextColor(onErr);
            c.card.setOnClickListener(v -> Routes.go(v, Routes.announcement(a.getId())));
            binding.urgentList.addView(c.getRoot());
        }
        int unread = announcementsVm.getUnreadCount();
        binding.announcementsTitle.setText("📢 Annonces du Campus" + (unread > 0 ? " (" + unread + " non lues)" : ""));
        binding.emptyAnnouncements.getRoot().setVisibility(latest.isEmpty() && urgent.isEmpty() ? View.VISIBLE : View.GONE);
        binding.latestList.removeAllViews();
        for (final Announcement a : latest) {
            ItemHomeAnnouncementBinding c = ItemHomeAnnouncementBinding.inflate(inflater, binding.latestList, false);
            c.title.setText(a.getTitle());
            c.snippet.setText(AnnouncementEngine.snippet(a.getBody(), 100));
            c.card.setCardBackgroundColor(color(c.card, com.google.android.material.R.attr.colorSurface));
            c.card.setCardElevation(1 * d);
            c.card.setStrokeWidth(Math.round(d));
            outline(c.card, 0.3f);
            c.title.setTextColor(color(c.card, com.google.android.material.R.attr.colorOnSurface));
            c.snippet.setTextColor(color(c.card, com.google.android.material.R.attr.colorOnSurfaceVariant));
            c.card.setOnClickListener(v -> Routes.go(v, Routes.announcement(a.getId())));
            binding.latestList.addView(c.getRoot());
        }

        // Actualités EMSI
        binding.newsErrorRow.setVisibility(newsError != null ? View.VISIBLE : View.GONE);
        binding.newsError.setText(newsError == null ? "" : "📰 Actualités indisponibles : " + newsError);
        binding.newsTitle.setVisibility(news.isEmpty() ? View.GONE : View.VISIBLE);
        binding.newsList.removeAllViews();
        for (final NewsItem n : news) {
            ItemHomeNewsBinding c = ItemHomeNewsBinding.inflate(inflater, binding.newsList, false);
            c.title.setText(n.getTitle());
            outline(c.card, 0.3f);
            c.card.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(n.getUrl())));
                } catch (Exception ignored) {
                    // runCatching { uriHandler.openUri(n.url) } : un lien invalide ne doit pas faire planter l'écran
                }
            });
            binding.newsList.addView(c.getRoot());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
