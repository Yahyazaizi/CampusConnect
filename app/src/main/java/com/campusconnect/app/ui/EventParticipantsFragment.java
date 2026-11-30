package com.campusconnect.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.campusconnect.app.data.Event;
import com.campusconnect.app.data.EventParticipant;
import com.campusconnect.app.data.ParticipantEngine;
import com.campusconnect.app.data.ParticipantFilter;
import com.campusconnect.app.data.ParticipantSummary;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.FragmentEventParticipantsBinding;
import com.google.android.material.chip.Chip;
import java.util.Collections;
import java.util.List;

/** Participants d'un événement : inscrits, présents, absents, annulés (ancien EventParticipantsScreen.kt). Argument : « id » (route event/{id}/participants). */
public class EventParticipantsFragment extends Fragment {
    public static final String ARG_EVENT_ID = "id";

    private FragmentEventParticipantsBinding binding;
    private EventsViewModel vm;
    private String eventId = "";
    private ParticipantFilter filter = ParticipantFilter.ALL;
    private ParticipantAdapter adapter;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentEventParticipantsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "events", EventsViewModel.class);
        eventId = requireArguments().getString(ARG_EVENT_ID, "");
        binding.header.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        binding.header.title.setText(com.campusconnect.app.R.string.participants_title_default);

        adapter = new ParticipantAdapter();
        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.list.setAdapter(adapter);

        for (final ParticipantFilter f : ParticipantFilter.values()) {
            Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setText(f.getLabel());
            chip.setCheckable(true);
            chip.setId(View.generateViewId());
            chip.setChecked(f == filter);
            chip.setOnClickListener(v -> {
                filter = f;
                render();
            });
            binding.filters.addView(chip);
        }

        vm.observeParticipants(eventId);   // LaunchedEffect(eventId)
        vm.getEvents().observe(getViewLifecycleOwner(), events -> render());
        vm.getParticipants().observe(getViewLifecycleOwner(), list -> render());
        vm.isParticipantsLoading().observe(getViewLifecycleOwner(), loading -> render());
        vm.getParticipantsError().observe(getViewLifecycleOwner(), error -> render());
        render();
    }

    private static <T> T value(LiveData<T> data, T fallback) {
        T v = data.getValue();
        return v != null ? v : fallback;
    }

    private void render() {
        if (binding == null) return;
        List<Event> events = value(vm.getEvents(), Collections.<Event>emptyList());
        List<EventParticipant> participants = value(vm.getParticipants(), Collections.<EventParticipant>emptyList());
        boolean loading = value(vm.isParticipantsLoading(), false);
        String error = vm.getParticipantsError().getValue();

        String title = null;
        for (Event e : events) if (eventId.equals(e.getId())) { title = e.getTitle(); break; }
        binding.header.title.setText(title != null ? title : getString(com.campusconnect.app.R.string.participants_title_default));

        ParticipantSummary s = ParticipantEngine.summary(participants);
        binding.summary.setText("Inscrits : " + s.getRegistered() + " · Présents : " + s.getPresent() + " · Annulés : " + s.getCancelled());

        List<EventParticipant> list = ParticipantEngine.filter(participants, filter);
        binding.loading.setVisibility(loading ? View.VISIBLE : View.GONE);
        boolean showError = !loading && error != null;
        binding.error.setVisibility(showError ? View.VISIBLE : View.GONE);
        binding.error.setText(error == null ? "" : error);
        boolean showList = !loading && !showError;
        binding.list.setVisibility(showList ? View.VISIBLE : View.GONE);
        binding.empty.setVisibility(showList && list.isEmpty() ? View.VISIBLE : View.GONE);
        adapter.submitList(list);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        vm.stopParticipants();   // DisposableEffect.onDispose
        binding = null;
    }
}
