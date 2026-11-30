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
import androidx.recyclerview.widget.LinearLayoutManager;
import com.campusconnect.app.R;
import com.campusconnect.app.data.DirectoryEntry;
import com.campusconnect.app.data.MessagingLogic;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.FragmentNewConversationBinding;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.divider.MaterialDividerItemDecoration;
import java.util.Collections;
import java.util.List;

/** Recherche d'un étudiant (annuaire) pour ouvrir ou créer une conversation privée (ancien NewConversationScreen). */
public class NewConversationFragment extends Fragment {
    private FragmentNewConversationBinding binding;
    private ConversationsViewModel vm;
    private DirectoryAdapter adapter;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentNewConversationBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "conversations", ConversationsViewModel.class);   // même instance que l'onglet Chat
        binding.back.setOnClickListener(v -> Routes.back(v));

        adapter = new DirectoryAdapter(entry ->
                vm.openWith(entry.getUid(), id -> {
                    if (binding != null) Routes.goPoppingTo(binding.getRoot(), Routes.conversation(id), R.id.conversationsFragment);
                }));
        binding.results.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.results.addItemDecoration(new MaterialDividerItemDecoration(requireContext(), MaterialDividerItemDecoration.VERTICAL));
        binding.results.setAdapter(adapter);

        binding.query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                String text = s.toString();
                String current = vm.getQuery().getValue();
                if (!text.equals(current == null ? "" : current)) vm.onQueryChange(text);
            }
        });

        vm.getQuery().observe(getViewLifecycleOwner(), q -> {
            String shown = String.valueOf(binding.query.getText());
            String wanted = q == null ? "" : q;
            if (!shown.equals(wanted)) binding.query.setText(wanted);
            render();
        });
        vm.getResults().observe(getViewLifecycleOwner(), x -> render());
        vm.isSearching().observe(getViewLifecycleOwner(), x -> render());
        vm.getSearchError().observe(getViewLifecycleOwner(), x -> render());
        vm.isOpening().observe(getViewLifecycleOwner(), x -> render());
        render();
    }

    private void render() {
        if (binding == null) return;
        String query = vm.getQuery().getValue() == null ? "" : vm.getQuery().getValue();
        List<DirectoryEntry> results = vm.getResults().getValue() == null ? Collections.<DirectoryEntry>emptyList() : vm.getResults().getValue();
        boolean searching = Boolean.TRUE.equals(vm.isSearching().getValue());
        String searchError = vm.getSearchError().getValue();
        boolean opening = Boolean.TRUE.equals(vm.isOpening().getValue());

        String message = null;
        boolean isError = false;
        boolean small = false;
        boolean spinner = false;
        if (searchError != null) {
            message = searchError;
            isError = true;
        } else if (Texts.isBlank(query)) {
            message = getString(R.string.new_conversation_hint_min);
            small = true;
        } else if (searching) {
            spinner = true;
        } else if (results.isEmpty() && MessagingLogic.searchPrefix(query) == null) {
            message = getString(R.string.new_conversation_hint_more);
            small = true;
        } else if (results.isEmpty()) {
            message = getString(R.string.new_conversation_none);
        }
        binding.searching.setVisibility(spinner ? View.VISIBLE : View.GONE);
        binding.status.setVisibility(message != null ? View.VISIBLE : View.GONE);
        if (message != null) {
            binding.status.setText(message);
            binding.status.setTextAppearance(small ? R.style.TextAppearance_Campus_BodySmall : R.style.TextAppearance_Campus_BodyLarge);
            binding.status.setTextColor(MaterialColors.getColor(binding.status,
                    isError ? com.google.android.material.R.attr.colorError : com.google.android.material.R.attr.colorOnSurface));
        }
        adapter.setEnabled(!opening);
        adapter.submitList(results);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        vm.resetSearch();   // DisposableEffect.onDispose
        binding = null;
    }
}
