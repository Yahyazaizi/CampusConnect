package com.campusconnect.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.campusconnect.app.data.Conversation;
import com.campusconnect.app.databinding.FragmentConversationsBinding;
import com.google.android.material.divider.MaterialDividerItemDecoration;
import java.util.Collections;
import java.util.List;

/** Onglet « Chat » : salon général conservé + conversations privées (ancien ConversationsScreen). */
public class ConversationsFragment extends Fragment {
    private FragmentConversationsBinding binding;
    private ConversationsViewModel vm;
    private ConversationAdapter adapter;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentConversationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "conversations", ConversationsViewModel.class);
        adapter = new ConversationAdapter(vm.getUid(), id -> Routes.go(view, Routes.conversation(id)));
        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.list.addItemDecoration(new MaterialDividerItemDecoration(requireContext(), MaterialDividerItemDecoration.VERTICAL));
        binding.list.setAdapter(adapter);

        binding.general.setOnClickListener(v -> Routes.go(v, Routes.chatGeneral()));
        binding.newChat.setOnClickListener(v -> Routes.go(v, Routes.chatNew()));
        binding.retry.setOnClickListener(v -> vm.reload());

        vm.isLoading().observe(getViewLifecycleOwner(), x -> render());
        vm.getError().observe(getViewLifecycleOwner(), x -> render());
        vm.getConversations().observe(getViewLifecycleOwner(), x -> render());
        render();
    }

    private void render() {
        if (binding == null) return;
        Boolean loadingValue = vm.isLoading().getValue();
        boolean loading = loadingValue == null || loadingValue;   // observeAsState(true)
        String error = vm.getError().getValue();
        List<Conversation> list = vm.getConversations().getValue();
        if (list == null) list = Collections.emptyList();

        boolean showError = !loading && error != null;
        boolean showEmpty = !loading && !showError && list.isEmpty();
        boolean showList = !loading && !showError && !list.isEmpty();
        binding.loading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.errorBox.setVisibility(showError ? View.VISIBLE : View.GONE);
        binding.error.setText(error == null ? "" : error);
        binding.emptyBox.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
        binding.list.setVisibility(showList ? View.VISIBLE : View.GONE);
        adapter.setNow(System.currentTimeMillis());
        adapter.submitList(list);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
