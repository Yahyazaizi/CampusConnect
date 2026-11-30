package com.campusconnect.app.ui;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Event;
import com.campusconnect.app.data.EventEngine;
import com.campusconnect.app.data.EventRegistration;
import com.campusconnect.app.data.Permission;
import com.campusconnect.app.data.Permissions;
import com.campusconnect.app.data.Role;
import com.campusconnect.app.databinding.FragmentEventsBinding;
import com.google.android.material.tabs.TabLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Liste des événements : à venir (et en cours), passés, historique personnel (ancien EventsScreen). */
public class EventsFragment extends Fragment {
    private static final String KEY_TAB = "events_tab";   // rememberSaveable { mutableStateOf(0) }

    private FragmentEventsBinding binding;
    private EventsViewModel vm;
    private ProfileViewModel profileVm;
    private NowLiveData now;
    private EventsAdapter adapter;
    private int tab = 0;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentEventsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        if (state != null) tab = state.getInt(KEY_TAB, 0);
        vm = SessionViewModels.get(this, "events", EventsViewModel.class);
        profileVm = SessionViewModels.get(this, "profile", ProfileViewModel.class);
        now = new NowLiveData();

        adapter = new EventsAdapter(id -> Routes.go(view, Routes.event(id)));
        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        final int gap = Math.round(8 * getResources().getDisplayMetrics().density);   // spacedBy(8.dp)
        binding.list.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override public void getItemOffsets(@NonNull Rect out, @NonNull View v, @NonNull RecyclerView parent, @NonNull RecyclerView.State s) {
                out.top = parent.getChildAdapterPosition(v) == 0 ? 0 : gap;
            }
        });
        binding.list.setAdapter(adapter);

        int[] titles = {R.string.events_tab_upcoming, R.string.events_tab_past, R.string.events_tab_mine};
        for (int t : titles) binding.tabs.addTab(binding.tabs.newTab().setText(t));
        TabLayout.Tab selected = binding.tabs.getTabAt(tab);
        if (selected != null) selected.select();
        binding.tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab t) { tab = t.getPosition(); render(); }
            @Override public void onTabUnselected(TabLayout.Tab t) { }
            @Override public void onTabReselected(TabLayout.Tab t) { }
        });

        binding.addEvent.setOnClickListener(v -> { vm.clearCreateState(); CreateEventDialog.show(this, vm); });
        binding.retry.setOnClickListener(v -> vm.start());

        androidx.lifecycle.LifecycleOwner owner = getViewLifecycleOwner();
        vm.getEvents().observe(owner, x -> render());
        vm.getRegistrations().observe(owner, x -> render());
        vm.isLoading().observe(owner, x -> render());
        vm.getError().observe(owner, x -> render());
        vm.getMessage().observe(owner, x -> render());
        now.observe(owner, x -> render());
        profileVm.getRole().observe(owner, x -> render());
        render();
    }

    private void render() {
        if (binding == null) return;
        List<Event> events = vm.getEvents().getValue();
        if (events == null) events = Collections.emptyList();                 // observeAsState(emptyList())
        Map<String, EventRegistration> registrations = vm.getRegistrations().getValue();
        if (registrations == null) registrations = Collections.emptyMap();    // observeAsState(emptyMap())
        Boolean loadingValue = vm.isLoading().getValue();
        boolean loading = loadingValue == null || loadingValue;               // observeAsState(true)
        String error = vm.getError().getValue();
        String message = vm.getMessage().getValue();
        Role roleValue = profileVm.getRole().getValue();
        Role role = roleValue == null ? Role.ETUDIANT : roleValue;            // observeAsState(Role.ETUDIANT)
        Long nowValue = now.getValue();
        long nowMs = nowValue == null ? System.currentTimeMillis() : nowValue;

        // Affichage seulement : les règles Firestore décident
        binding.addEvent.setVisibility(Permissions.has(role, Permission.MANAGE_EVENTS) ? View.VISIBLE : View.GONE);
        binding.message.setVisibility(message == null ? View.GONE : View.VISIBLE);
        binding.message.setText(message == null ? "" : message);

        boolean showError = !loading && error != null;
        boolean showList = !loading && !showError;
        binding.loading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.errorBox.setVisibility(showError ? View.VISIBLE : View.GONE);
        binding.error.setText(error == null ? "" : error);
        binding.list.setVisibility(showList ? View.VISIBLE : View.GONE);
        if (!showList) return;

        List<EventsAdapter.Row> rows = new ArrayList<>();
        if (tab == 2) {
            List<EventRegistration> items = new ArrayList<>(registrations.values());
            // sortedByDescending { registeredAt?.toDate()?.time ?: 0L }
            Collections.sort(items, (x, y) -> Long.compare(registeredAtMs(y), registeredAtMs(x)));
            if (items.isEmpty()) rows.add(EventsAdapter.Row.empty(getString(R.string.events_empty_history)));
            for (EventRegistration r : items) {
                Event live = null;
                for (Event e : events) if (e.getId().equals(r.getId())) { live = e; break; }
                Long end = live != null ? Long.valueOf(EventEngine.endMillis(live)) : EventEngine.registrationEndMillis(r);
                String label = EventEngine.historyLabel(r, end, nowMs);
                rows.add(EventsAdapter.Row.history(r, live != null, label));
            }
        } else {
            List<Event> list = tab == 0 ? EventEngine.upcoming(events, nowMs) : EventEngine.past(events, nowMs);
            if (list.isEmpty()) rows.add(EventsAdapter.Row.empty(getString(tab == 0 ? R.string.events_empty_upcoming : R.string.events_empty_past)));
            for (Event e : list) rows.add(EventsAdapter.Row.event(e, registrations.get(e.getId()), nowMs));
        }
        adapter.submitList(rows);
    }

    private static long registeredAtMs(EventRegistration r) {
        return r.getRegisteredAt() != null ? r.getRegisteredAt().toDate().getTime() : 0L;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(KEY_TAB, tab);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        vm.clearMessage();            // DisposableEffect(Unit) { onDispose { vm.clearMessage() } }
        binding = null;
    }
}
