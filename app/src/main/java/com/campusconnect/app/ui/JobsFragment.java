package com.campusconnect.app.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.campusconnect.app.R;
import com.campusconnect.app.data.JobCategory;
import com.campusconnect.app.data.JobOpportunity;
import com.campusconnect.app.databinding.FragmentJobsBinding;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import java.util.Collections;
import java.util.List;

/** Offres & stages : recherche, catégories, favoris (ancien JobsScreen.kt). */
public class JobsFragment extends Fragment {
    private FragmentJobsBinding binding;
    private JobsViewModel vm;
    private JobAdapter adapter;
    private boolean updatingSearch;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentJobsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "jobs", JobsViewModel.class);
        adapter = new JobAdapter(new JobAdapter.Listener() {
            @Override public void onOpen(String id) { Routes.go(binding.getRoot(), Routes.jobDetail(id)); }
            @Override public void onBookmark(String id) { vm.toggleBookmark(id); }
        });
        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.list.setAdapter(adapter);
        binding.bookmarksOnly.setOnClickListener(v -> vm.toggleBookmarksOnly());

        binding.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { if (!updatingSearch) vm.onSearchQueryChange(s.toString()); }
        });

        // Filtres par catégorie (FilterChip, sélection = vert EMSI + texte blanc)
        JobCategory[] shown = {JobCategory.ALL, JobCategory.INFORMATIQUE, JobCategory.IA_DATA, JobCategory.RESEAUX, JobCategory.GENIE_CIVIL};
        for (JobCategory cat : shown) {
            final String label = cat.getLabel();
            Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setText(label);
            chip.setCheckable(true);
            chip.setId(View.generateViewId());
            chip.setChipBackgroundColorResource(R.color.chip_notif_bg);
            chip.setTextColor(requireContext().getColorStateList(R.color.chip_notif_text));
            chip.setCheckedIconVisible(true);
            chip.setOnClickListener(v -> vm.onCategorySelect(label));
            binding.categories.addView(chip);
        }

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getJobs().observe(owner, x -> render());
        vm.getSearchQuery().observe(owner, x -> render());
        vm.getSelectedCategory().observe(owner, x -> render());
        vm.getBookmarksOnly().observe(owner, x -> render());
        vm.getSelectedContractType().observe(owner, x -> render());
        render();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void render() {
        if (binding == null) return;
        List<JobOpportunity> raw = vm.getJobs().getValue();
        if (raw == null) raw = Collections.emptyList();
        String query = vm.getSearchQuery().getValue() == null ? "" : vm.getSearchQuery().getValue();
        String category = vm.getSelectedCategory().getValue();
        boolean bookmarksOnly = Boolean.TRUE.equals(vm.getBookmarksOnly().getValue());
        List<JobOpportunity> filtered = vm.filterJobs(raw);

        // Bouton favoris : fond or 20 % + icône or, sinon surfaceVariant + onSurfaceVariant
        int gold = JobUi.gold(requireContext());
        if (bookmarksOnly) JobUi.circleBackground(binding.bookmarksOnly, gold, 0.2f);
        else JobUi.circleBackground(binding.bookmarksOnly, MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorSurfaceVariant), 1f);
        binding.bookmarksOnly.setImageResource(bookmarksOnly ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_border);
        binding.bookmarksOnly.setColorFilter(bookmarksOnly ? gold : MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorOnSurfaceVariant));

        String current = binding.search.getText() == null ? "" : binding.search.getText().toString();
        if (!current.equals(query)) {
            updatingSearch = true;
            binding.search.setText(query);
            binding.search.setSelection(query.length());
            updatingSearch = false;
        }
        for (int i = 0; i < binding.categories.getChildCount(); i++) {
            Chip chip = (Chip) binding.categories.getChildAt(i);
            chip.setChecked(chip.getText().toString().equals(category));
        }
        binding.empty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        binding.list.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
        adapter.submitList(filtered);
    }
}
