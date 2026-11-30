package com.campusconnect.app.ui;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.campusconnect.app.data.ChatMessage;
import com.campusconnect.app.databinding.ItemChatMessageBinding;
import com.google.android.material.color.MaterialColors;
import java.util.Objects;

/** Bulles du salon général : les miens à droite (primaryContainer), les autres à gauche (surfaceVariant). */
final class ChatMessageAdapter extends ListAdapter<ChatMessage, ChatMessageAdapter.Holder> {
    private final String uid;

    ChatMessageAdapter(String uid) {
        super(new DiffUtil.ItemCallback<ChatMessage>() {
            @Override public boolean areItemsTheSame(@NonNull ChatMessage a, @NonNull ChatMessage b) {
                return Objects.equals(a.getId(), b.getId());
            }
            @Override public boolean areContentsTheSame(@NonNull ChatMessage a, @NonNull ChatMessage b) {
                return Objects.equals(a.getSenderId(), b.getSenderId()) && Objects.equals(a.getSenderName(), b.getSenderName())
                        && Objects.equals(a.getText(), b.getText());
            }
        });
        this.uid = uid;
    }

    @NonNull @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemChatMessageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ChatMessage m = getItem(position);
        ItemChatMessageBinding b = holder.binding;
        boolean mine = Objects.equals(m.getSenderId(), uid);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) b.bubble.getLayoutParams();
        lp.gravity = mine ? Gravity.END : Gravity.START;
        b.bubble.setLayoutParams(lp);
        b.bubble.setCardBackgroundColor(MaterialColors.getColor(b.bubble,
                mine ? com.google.android.material.R.attr.colorPrimaryContainer : com.google.android.material.R.attr.colorSurfaceVariant));
        b.sender.setVisibility(mine ? android.view.View.GONE : android.view.View.VISIBLE);
        b.sender.setText(m.getSenderName());
        b.text.setText(m.getText());
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemChatMessageBinding binding;
        Holder(ItemChatMessageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
