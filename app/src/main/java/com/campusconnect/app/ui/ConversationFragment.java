package com.campusconnect.app.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.campusconnect.app.R;
import com.campusconnect.app.data.ChatLimits;
import com.campusconnect.app.data.ChatMember;
import com.campusconnect.app.data.Conversation;
import com.campusconnect.app.data.MessagingLogic;
import com.campusconnect.app.data.PrivateMessage;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.FragmentConversationBinding;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Discussion privée : temps réel, historique paginé (chargé en remontant), séparateurs de jour (ancien ConversationScreen). Argument : « id ». */
public class ConversationFragment extends Fragment {
    public static final String ARG_ID = "id";

    private FragmentConversationBinding binding;
    private ConversationViewModel vm;
    private PrivateMessageAdapter adapter;
    private LinearLayoutManager layoutManager;
    private String lastNewestId;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentConversationBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        final String id = requireArguments().getString(ARG_ID, "");
        // viewModel(viewModelStoreOwner = entry, factory = { ConversationViewModel(id) }) : le ViewModel vit AVEC l'entrée de pile de
        // navigation (détruit quand on quitte la conversation : les écoutes temps réel s'arrêtent, aucune donnée ne survit à la session).
        NavBackStackEntry entry = Routes.controller(view).getBackStackEntry(R.id.conversationFragment);
        vm = new ViewModelProvider(entry, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                return (T) new ConversationViewModel(id);
            }
        }).get(ConversationViewModel.class);

        ImeInsets.apply(binding.getRoot());
        binding.back.setOnClickListener(v -> Routes.back(v));

        adapter = new PrivateMessageAdapter(() -> vm.loadOlder());
        layoutManager = new LinearLayoutManager(requireContext());
        layoutManager.setReverseLayout(true);
        binding.messages.setLayoutManager(layoutManager);
        binding.messages.setAdapter(adapter);
        binding.messages.setItemAnimator(null);

        binding.retry.setOnClickListener(v -> vm.start());
        binding.input.setFilters(new InputFilter[] { new InputFilter.LengthFilter(ChatLimits.TEXT_MAX) });
        binding.input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                binding.send.setEnabled(Texts.isNotBlank(s.toString()));
                vm.clearSendError();
            }
        });
        binding.send.setOnClickListener(v -> {
            if (vm.send(String.valueOf(binding.input.getText()))) binding.input.setText("");
        });

        vm.getConversation().observe(getViewLifecycleOwner(), x -> render());
        vm.getMessages().observe(getViewLifecycleOwner(), x -> render());
        vm.isLoading().observe(getViewLifecycleOwner(), x -> render());
        vm.getError().observe(getViewLifecycleOwner(), x -> render());
        vm.getHasMore().observe(getViewLifecycleOwner(), x -> render());
        vm.isLoadingOlder().observe(getViewLifecycleOwner(), x -> render());
        vm.getSendError().observe(getViewLifecycleOwner(), x -> render());
        render();
    }

    /** Visible : marquer comme lu, et ne pas notifier cette conversation pendant qu'elle est ouverte. */
    @Override
    public void onStart() {
        super.onStart();
        vm.setActive(true);
        PendingNavigation.activeConversationId = vm.getConversationId();
    }

    @Override
    public void onStop() {
        super.onStop();
        vm.setActive(false);
        if (vm.getConversationId().equals(PendingNavigation.activeConversationId)) PendingNavigation.activeConversationId = null;
    }

    private void render() {
        if (binding == null) return;
        Conversation conversation = vm.getConversation().getValue();
        List<PrivateMessage> messages = vm.getMessages().getValue() == null
                ? Collections.<PrivateMessage>emptyList() : vm.getMessages().getValue();
        Boolean loadingValue = vm.isLoading().getValue();
        boolean loading = loadingValue == null || loadingValue;   // observeAsState(true)
        String convError = vm.getError().getValue();
        boolean hasMore = Boolean.TRUE.equals(vm.getHasMore().getValue());
        boolean loadingOlder = Boolean.TRUE.equals(vm.isLoadingOlder().getValue());
        String sendError = vm.getSendError().getValue();
        String me = vm.getUid();

        // En-tête
        ChatMember other = conversation == null ? null : MessagingLogic.otherMember(conversation, me);
        String otherName = other == null ? "" : other.getName();
        String otherUid = conversation == null ? null : MessagingLogic.otherUid(conversation, me);
        binding.avatar.bind(otherName, other == null ? "" : other.getPhotoUrl(), otherUid == null ? "" : otherUid, 40);
        binding.title.setText(Texts.isNotBlank(otherName) ? otherName : getString(R.string.conversation_default_title));

        // États
        boolean showError = !loading && convError != null;
        boolean showEmpty = !loading && !showError && messages.isEmpty();
        boolean showList = !loading && !showError && !messages.isEmpty();
        binding.loading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.errorBox.setVisibility(showError ? View.VISIBLE : View.GONE);
        binding.error.setText(convError == null ? "" : convError);
        binding.empty.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
        binding.messages.setVisibility(showList ? View.VISIBLE : View.GONE);
        binding.sendError.setVisibility(sendError != null ? View.VISIBLE : View.GONE);
        binding.sendError.setText(sendError == null ? "" : sendError);

        // Lignes (le plus récent d'abord)
        long now = System.currentTimeMillis();
        List<PrivateMessageAdapter.Row> rows = new ArrayList<>();
        int n = messages.size();
        for (int i = 0; i < n; i++) {
            PrivateMessage m = messages.get(n - 1 - i);                          // asReversed()
            PrivateMessage older = i + 1 < n ? messages.get(n - 2 - i) : null;
            Long at = m.getCreatedAt() == null ? null : m.getCreatedAt().toDate().getTime();
            Long olderAt = older == null || older.getCreatedAt() == null ? null : older.getCreatedAt().toDate().getTime();
            boolean firstOfDay = olderAt != null ? !MessagingLogic.sameDay(at != null ? at : olderAt, olderAt) : !hasMore;
            String separator = at != null && firstOfDay ? MessagingLogic.dayLabel(at, now) : null;
            rows.add(PrivateMessageAdapter.Row.message(m.getId(), separator, m.getText(),
                    at == null ? "" : MessagingLogic.timeText(at), me.equals(m.getSenderId())));
        }
        if (hasMore) rows.add(PrivateMessageAdapter.Row.olderFooter(loadingOlder));

        // Nouveau message : on reste en bas (index 0 = le plus récent)
        final String newestId = messages.isEmpty() ? null : messages.get(messages.size() - 1).getId();
        final boolean newestChanged = newestId != null && !newestId.equals(lastNewestId);
        lastNewestId = newestId;
        adapter.submitList(rows, () -> {
            if (binding != null && newestChanged) binding.messages.smoothScrollToPosition(0);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
