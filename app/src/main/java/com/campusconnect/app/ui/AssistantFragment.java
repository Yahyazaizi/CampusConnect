package com.campusconnect.app.ui;

import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.Observer;
import com.campusconnect.app.data.AssistantContent;
import com.campusconnect.app.data.AssistantFailure;
import com.campusconnect.app.data.AssistantLang;
import com.campusconnect.app.data.AssistantMessage;
import com.campusconnect.app.data.AssistantRole;
import com.campusconnect.app.data.AssistantStrings;
import com.campusconnect.app.data.ChatLogic;
import com.campusconnect.app.data.ChatSummary;
import com.campusconnect.app.data.Referral;
import com.campusconnect.app.data.Suggestion;
import com.campusconnect.app.databinding.DialogAssistantHistoryBinding;
import com.campusconnect.app.databinding.FragmentAssistantBinding;
import com.campusconnect.app.databinding.ItemAssistantBubbleBinding;
import com.campusconnect.app.databinding.ItemAssistantChatRowBinding;
import com.campusconnect.app.databinding.ItemAssistantThinkingBinding;
import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Assistant campus : conversation, langue FR / AR (interface inversée en arabe), historique, questions suggérées (ancien AssistantScreen.kt). */
public class AssistantFragment extends Fragment {
    private FragmentAssistantBinding binding;
    private AssistantViewModel vm;
    private int lastCount = -1;
    private Dialog historyDialog;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentAssistantBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "ai", AssistantViewModel.class);
        ImeInsets.apply(binding.root);
        lastCount = -1;

        binding.back.setOnClickListener(v -> Routes.back(v));
        binding.langFr.setOnClickListener(v -> vm.setLanguage(AssistantLang.FR));
        binding.langAr.setOnClickListener(v -> vm.setLanguage(AssistantLang.AR));
        binding.history.setOnClickListener(v -> showHistory());
        binding.newChat.setOnClickListener(v -> vm.newChat());
        binding.failureRetry.setOnClickListener(v -> vm.retry());
        binding.failureClose.setOnClickListener(v -> vm.dismissFailure());
        binding.send.setOnClickListener(v -> send());

        // onValueChange = { if (it.length <= MAX_QUESTION) input = it }
        binding.input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(ChatLogic.MAX_QUESTION)});
        binding.input.setRawInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        binding.input.setOnEditorActionListener((tv, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) { send(); return true; }
            return false;
        });
        binding.input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { updateSendEnabled(); }
        });

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getLang().observe(owner, x -> render());
        vm.getMessages().observe(owner, x -> render());
        vm.isThinking().observe(owner, x -> render());
        vm.getFailure().observe(owner, x -> render());
        vm.getCooldownSec().observe(owner, x -> render());
        render();
    }

    @Override
    public void onDestroyView() {
        if (historyDialog != null) { historyDialog.dismiss(); historyDialog = null; }
        binding = null;
        super.onDestroyView();
    }

    private AssistantLang lang() { AssistantLang l = vm.getLang().getValue(); return l == null ? AssistantLang.FR : l; }
    private boolean thinking() { return Boolean.TRUE.equals(vm.isThinking().getValue()); }
    private int cooldown() { Integer c = vm.getCooldownSec().getValue(); return c == null ? 0 : c; }
    private String input() { return binding.input.getText() == null ? "" : binding.input.getText().toString(); }

    private void updateSendEnabled() {
        if (binding != null) binding.send.setEnabled(ChatLogic.canSend(input(), thinking(), cooldown()));
    }

    private void send() {
        if (ChatLogic.canSend(input(), thinking(), cooldown())) {
            vm.ask(input());
            binding.input.setText("");
        }
    }

    private void render() {
        if (binding == null) return;
        final AssistantLang lang = lang();
        List<AssistantMessage> messages = vm.getMessages().getValue();
        if (messages == null) messages = Collections.emptyList();
        boolean thinking = thinking();
        AssistantFailure failure = vm.getFailure().getValue();
        int cooldown = cooldown();
        AssistantStrings s = AssistantContent.strings(lang);

        // L'interface s'inverse (RTL) quand l'arabe est choisi
        binding.root.setLayoutDirection(lang == AssistantLang.AR ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        binding.title.setText(s.getTitle());
        binding.langFr.setChecked(lang == AssistantLang.FR);
        binding.langAr.setChecked(lang == AssistantLang.AR);
        binding.history.setContentDescription(s.getHistory());
        binding.newChat.setContentDescription(s.getNewChat());
        binding.disclaimer.setText(s.getDisclaimer());
        binding.inputLayout.setPlaceholderText(s.getPlaceholder());
        binding.send.setContentDescription(s.getSend());
        binding.failureClose.setContentDescription(s.getClose());

        // --- Messages ---
        binding.messages.removeAllViews();
        if (messages.isEmpty()) addBubble(new AssistantMessage(AssistantRole.ASSISTANT, s.getGreeting()), s);
        for (AssistantMessage m : messages) addBubble(m, s);
        if (thinking) {
            ItemAssistantThinkingBinding t = ItemAssistantThinkingBinding.inflate(getLayoutInflater(), binding.messages, true);
            t.text.setText(s.getThinking());
        }
        // Défile jusqu'au dernier élément (message, « je réfléchis… » ou message d'accueil)
        int count = messages.size() + (thinking ? 1 : 0) + (messages.isEmpty() ? 1 : 0);
        if (count != lastCount && count > 0) {
            binding.scroll.post(() -> { if (binding != null) binding.scroll.fullScroll(View.FOCUS_DOWN); });
        }
        lastCount = count;

        // --- Erreur (réseau, limite, configuration…) avec réessai quand il a un sens ---
        binding.failureCard.setVisibility(failure != null ? View.VISIBLE : View.GONE);
        if (failure != null) {
            String wait = cooldown > 0 ? " (" + ChatLogic.waitLabel(cooldown, lang) + ")" : "";
            binding.failureText.setText(failure.getMessage() + wait);
            binding.failureRetry.setVisibility(failure.getRetryable() ? View.VISIBLE : View.GONE);
            binding.failureRetry.setText(s.getRetry());
            binding.failureRetry.setEnabled(cooldown == 0 && !thinking);
        }

        // --- Questions suggérées ---
        binding.suggestions.removeAllViews();
        for (final Suggestion sg : AssistantContent.suggestions) {
            Chip chip = new Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle);
            chip.setText(sg.text(lang));
            chip.setEnabled(!thinking && cooldown == 0);
            chip.setOnClickListener(v -> vm.ask(sg.text(lang), sg.getTopic()));
            binding.suggestions.addView(chip);
        }
        updateSendEnabled();
    }

    private void addBubble(AssistantMessage m, AssistantStrings s) {
        boolean mine = m.getRole() == AssistantRole.USER;
        ItemAssistantBubbleBinding b = ItemAssistantBubbleBinding.inflate(getLayoutInflater(), binding.messages, true);
        ConstraintLayout.LayoutParams lp = (ConstraintLayout.LayoutParams) b.bubble.getLayoutParams();
        lp.horizontalBias = mine ? 1f : 0f;
        b.bubble.setLayoutParams(lp);
        b.bubble.setCardBackgroundColor(MaterialColors.getColor(b.getRoot(),
                mine ? com.google.android.material.R.attr.colorPrimaryContainer : com.google.android.material.R.attr.colorSurfaceVariant));
        b.text.setText(m.getText());
        boolean hasSources = !m.getSources().isEmpty();
        b.sources.setVisibility(hasSources ? View.VISIBLE : View.GONE);
        if (hasSources) b.sources.setText(s.getSources() + " : " + String.join(" • ", m.getSources()));
        Referral r = m.getReferral();
        b.referral.setVisibility(r != null ? View.VISIBLE : View.GONE);
        if (r != null) bindReferral(b, r, s);
    }

    /** Service administratif à contacter quand la réponse n'est pas dans les documents validés. */
    private void bindReferral(ItemAssistantBubbleBinding b, final Referral r, AssistantStrings s) {
        b.refLabel.setText(s.getContactService());
        b.refName.setText(r.getName());
        setOptional(b.refHours, r.getHours());
        setOptional(b.refLocation, r.getLocation());
        if (r.getEmail() != null) {
            b.refWrite.setVisibility(View.VISIBLE);
            b.refWrite.setText(s.getWrite());
            b.refWrite.setOnClickListener(v -> open("mailto:" + r.getEmail()));
        }
        if (r.getPhone() != null) {
            b.refCall.setVisibility(View.VISIBLE);
            b.refCall.setText(s.getCall());
            b.refCall.setOnClickListener(v -> open("tel:" + r.getPhone()));
        }
    }

    private static void setOptional(TextView tv, @Nullable String value) {
        tv.setVisibility(value != null ? View.VISIBLE : View.GONE);
        if (value != null) tv.setText(value);
    }

    private void open(String uri) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri))); } catch (Exception ignored) { }   // runCatching { uri.openUri(…) }
    }

    // --- Historique des conversations -----------------------------------------------------------------------------

    private void showHistory() {
        if (historyDialog != null) historyDialog.dismiss();
        AssistantStrings s = AssistantContent.strings(lang());
        final DialogAssistantHistoryBinding h = DialogAssistantHistoryBinding.inflate(LayoutInflater.from(requireContext()));
        final Observer<List<ChatSummary>> observer = chats -> fillHistory(h, chats);
        final Dialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(s.getHistory())
                .setView(h.getRoot())
                .setPositiveButton(s.getClose(), null)
                .create();
        d.setOnDismissListener(x -> vm.getChats().removeObserver(observer));
        vm.getChats().observe(getViewLifecycleOwner(), observer);
        d.show();
        historyDialog = d;
    }

    private void fillHistory(DialogAssistantHistoryBinding h, List<ChatSummary> chats) {
        AssistantStrings s = AssistantContent.strings(lang());
        List<ChatSummary> list = chats == null ? new ArrayList<ChatSummary>() : chats;
        h.empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        h.empty.setText(s.getNoHistory());
        h.list.removeAllViews();
        for (final ChatSummary c : list) {
            ItemAssistantChatRowBinding row = ItemAssistantChatRowBinding.inflate(getLayoutInflater(), h.list, true);
            row.open.setText(c.getTitle());
            row.delete.setContentDescription(s.getDelete());
            row.open.setOnClickListener(v -> {
                vm.openChat(c.getId());
                if (historyDialog != null) historyDialog.dismiss();
            });
            row.delete.setOnClickListener(v -> vm.deleteChat(c.getId()));
        }
    }
}
