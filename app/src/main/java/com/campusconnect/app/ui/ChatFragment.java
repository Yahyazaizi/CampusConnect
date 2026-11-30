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
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.FragmentChatBinding;

/** Salon général (ancien ChatScreen.kt). */
public class ChatFragment extends Fragment {
    private FragmentChatBinding binding;
    private int lastSize = 0;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentChatBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        final ChatViewModel vm = SessionViewModels.get(this, "chat", ChatViewModel.class);
        ImeInsets.apply(binding.getRoot());
        binding.back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        final ChatMessageAdapter adapter = new ChatMessageAdapter(vm.getUid());
        binding.messages.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.messages.setAdapter(adapter);
        lastSize = 0;
        vm.getMessages().observe(getViewLifecycleOwner(), list -> adapter.submitList(list, () -> {
            // Comme LaunchedEffect(messages.size) : on ne défile que si le nombre de messages a changé.
            if (binding != null && !list.isEmpty() && list.size() != lastSize) {
                binding.messages.smoothScrollToPosition(list.size() - 1);
            }
            lastSize = list.size();
        }));

        binding.input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                binding.send.setEnabled(Texts.isNotBlank(s.toString()));
            }
        });
        binding.send.setOnClickListener(v -> {
            vm.send(String.valueOf(binding.input.getText()));
            binding.input.setText("");
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
