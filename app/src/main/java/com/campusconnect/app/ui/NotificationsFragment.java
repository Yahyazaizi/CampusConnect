package com.campusconnect.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.graphics.Rect;
import com.campusconnect.app.R;
import com.campusconnect.app.data.CampusNotification;
import com.campusconnect.app.data.NotificationType;
import com.campusconnect.app.databinding.FragmentNotificationsBinding;
import com.google.android.material.chip.Chip;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Centre de notifications (ancien NotificationsScreen). Le ViewModel est celui de la session (clé « notif_&lt;uid&gt; »). */
public class NotificationsFragment extends Fragment {
    private static final long ONE_DAY_SEC = 86400L;

    private FragmentNotificationsBinding binding;
    private NotificationsViewModel vm;
    private NotificationAdapter adapter;
    /** Chips dans l'ordre : Toutes, Offres, Annonces, Messages. */
    private final List<Chip> chips = new ArrayList<>();
    private static final NotificationType[] FILTERS = {null, NotificationType.JOB, NotificationType.ANNOUNCEMENT, NotificationType.MESSAGE};

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentNotificationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "notif", NotificationsViewModel.class);
        adapter = new NotificationAdapter(this::open);
        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        final int gap = Math.round(12 * getResources().getDisplayMetrics().density);   // verticalArrangement = spacedBy(12.dp)
        binding.list.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override public void getItemOffsets(@NonNull Rect out, @NonNull View v, @NonNull RecyclerView parent, @NonNull RecyclerView.State s) {
                out.top = parent.getChildAdapterPosition(v) == 0 ? 0 : gap;
            }
        });
        binding.list.setAdapter(adapter);

        int[] labels = {R.string.notifications_filter_all, R.string.notifications_filter_jobs,
                R.string.notifications_filter_announcements, R.string.notifications_filter_messages};
        for (int i = 0; i < FILTERS.length; i++) {
            final NotificationType type = FILTERS[i];
            Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setText(labels[i]);
            chip.setCheckable(true);
            chip.setChipBackgroundColor(ContextCompat.getColorStateList(requireContext(), R.color.chip_notif_bg));
            chip.setTextColor(ContextCompat.getColorStateList(requireContext(), R.color.chip_notif_text));
            chip.setOnClickListener(v -> { vm.setFilter(type); render(); });
            binding.filters.addView(chip);
            chips.add(chip);
        }
        binding.markAll.setOnClickListener(v -> vm.markAllAsRead());

        vm.getNotifications().observe(getViewLifecycleOwner(), x -> render());
        vm.getUnreadCount().observe(getViewLifecycleOwner(), x -> render());
        vm.getSelectedFilter().observe(getViewLifecycleOwner(), x -> render());
        render();
    }

    /** onOpenTarget de MainScaffold : JOB → job_detail, ANNOUNCEMENT → announcement, MESSAGE → conversation, EVENT → events, SYSTEM → rien. */
    private void open(CampusNotification n) {
        vm.markAsRead(n.getId());
        View v = binding.getRoot();
        switch (n.getType()) {
            case JOB: Routes.go(v, Routes.jobDetail(n.getTargetId())); break;
            case ANNOUNCEMENT: Routes.go(v, Routes.announcement(n.getTargetId())); break;
            case MESSAGE: Routes.go(v, Routes.conversation(n.getTargetId())); break;
            case EVENT: Routes.go(v, Routes.events()); break;
            default: break;
        }
    }

    private void render() {
        if (binding == null) return;
        List<CampusNotification> all = vm.getNotifications().getValue();
        if (all == null) all = Collections.emptyList();            // observeAsState(emptyList())
        Integer unreadValue = vm.getUnreadCount().getValue();
        int unread = unreadValue == null ? 0 : unreadValue;        // observeAsState(0)
        NotificationType filter = vm.getSelectedFilter().getValue();

        binding.newBadge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        if (unread > 0) binding.newBadge.setText(getResources().getQuantityString(R.plurals.notifications_new_count, unread, unread));
        binding.markAll.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < chips.size(); i++) chips.get(i).setChecked(FILTERS[i] == filter);

        List<CampusNotification> today = new ArrayList<>(), yesterday = new ArrayList<>(), earlier = new ArrayList<>();
        long nowSec = System.currentTimeMillis() / 1000;
        boolean any = false;
        for (CampusNotification n : all) {
            if (filter != null && n.getType() != filter) continue;
            any = true;
            long age = nowSec - n.getTimestamp().getSeconds();
            if (age < ONE_DAY_SEC) today.add(n);
            else if (age < ONE_DAY_SEC * 2) yesterday.add(n);
            else earlier.add(n);
        }

        List<NotificationAdapter.Row> rows = new ArrayList<>();
        addSection(rows, getString(R.string.notifications_section_today), today);
        addSection(rows, getString(R.string.notifications_section_yesterday), yesterday);
        addSection(rows, getString(R.string.notifications_section_earlier), earlier);
        binding.emptyBox.setVisibility(any ? View.GONE : View.VISIBLE);
        binding.list.setVisibility(any ? View.VISIBLE : View.GONE);
        adapter.submitList(rows);
    }

    private static void addSection(List<NotificationAdapter.Row> rows, String title, List<CampusNotification> items) {
        if (items.isEmpty()) return;
        rows.add(NotificationAdapter.Row.header(title));
        for (CampusNotification n : items) rows.add(NotificationAdapter.Row.of(n));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        chips.clear();
        binding = null;
    }
}
