package com.campusconnect.app.ui;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.campusconnect.app.data.ChatMember;
import com.campusconnect.app.data.Conversation;
import com.campusconnect.app.data.MessagingLogic;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.ItemConversationBinding;
import com.google.firebase.Timestamp;
import java.util.Objects;

/** Ligne de conversation privée (ancien ConversationRow). */
final class ConversationAdapter extends ListAdapter<Conversation, ConversationAdapter.Holder> {
    interface OnClick { void onClick(String conversationId); }

    private final String me;
    private final OnClick onClick;
    private long nowMs = System.currentTimeMillis();

    ConversationAdapter(String me, OnClick onClick) {
        super(new DiffUtil.ItemCallback<Conversation>() {
            @Override public boolean areItemsTheSame(@NonNull Conversation a, @NonNull Conversation b) {
                return Objects.equals(a.getId(), b.getId());
            }
            // Conversation.equals() compare tous les champs affichés (membres, non-lus, dernier message, dates).
            @Override public boolean areContentsTheSame(@NonNull Conversation a, @NonNull Conversation b) {
                return a.equals(b);
            }
        });
        this.me = me;
        this.onClick = onClick;
    }

    void setNow(long nowMs) { this.nowMs = nowMs; }

    @NonNull @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemConversationBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        final Conversation c = getItem(position);
        ItemConversationBinding b = holder.binding;
        ChatMember other = MessagingLogic.otherMember(c, me);
        int unread = MessagingLogic.unreadFor(c, me);
        Timestamp last = c.getLastMessageAt() != null ? c.getLastMessageAt() : c.getCreatedAt();
        String otherUid = MessagingLogic.otherUid(c, me);

        b.avatar.bind(other.getName(), other.getPhotoUrl(), otherUid == null ? "" : otherUid, 48);
        b.name.setText(Texts.isBlank(other.getName()) ? "Étudiant" : other.getName());
        b.name.setTypeface(null, unread > 0 ? Typeface.BOLD : Typeface.NORMAL);
        b.preview.setText(MessagingLogic.preview(c, me));
        // SemiBold (600) n'existe pas en Vues avant API 28 : sans-serif-medium (500) en approximation.
        b.preview.setTypeface(unread > 0 ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.DEFAULT);
        b.time.setText(last == null ? "" : MessagingLogic.listTime(last.toDate().getTime(), nowMs));
        if (unread > 0) {
            b.badge.setVisibility(View.VISIBLE);
            b.badge.setText(unread > 99 ? "99+" : String.valueOf(unread));
        } else {
            b.badge.setVisibility(View.GONE);
        }
        b.getRoot().setOnClickListener(v -> onClick.onClick(c.getId()));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemConversationBinding binding;
        Holder(ItemConversationBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
