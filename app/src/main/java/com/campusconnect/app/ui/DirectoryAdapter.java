package com.campusconnect.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.campusconnect.app.data.DirectoryEntry;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.ItemDirectoryEntryBinding;
import java.util.Objects;

/** Résultats de recherche d'étudiants (ancien LazyColumn de NewConversationScreen). */
final class DirectoryAdapter extends ListAdapter<DirectoryEntry, DirectoryAdapter.Holder> {
    interface OnClick { void onClick(DirectoryEntry entry); }

    private final OnClick onClick;
    private boolean enabled = true;   // clickable(enabled = !opening)

    DirectoryAdapter(OnClick onClick) {
        super(new DiffUtil.ItemCallback<DirectoryEntry>() {
            @Override public boolean areItemsTheSame(@NonNull DirectoryEntry a, @NonNull DirectoryEntry b) {
                return Objects.equals(a.getUid(), b.getUid());
            }
            @Override public boolean areContentsTheSame(@NonNull DirectoryEntry a, @NonNull DirectoryEntry b) {
                return Objects.equals(a.getName(), b.getName()) && Objects.equals(a.getPhotoUrl(), b.getPhotoUrl())
                        && Objects.equals(a.getFiliere(), b.getFiliere()) && a.getAnneeEtude() == b.getAnneeEtude();
            }
        });
        this.onClick = onClick;
    }

    void setEnabled(boolean enabled) {
        if (this.enabled != enabled) {
            this.enabled = enabled;
            notifyItemRangeChanged(0, getItemCount());
        }
    }

    @NonNull @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemDirectoryEntryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        final DirectoryEntry u = getItem(position);
        ItemDirectoryEntryBinding b = holder.binding;
        b.avatar.bind(u.getName(), u.getPhotoUrl(), u.getUid(), 48);
        b.name.setText(u.getName());
        StringBuilder sub = new StringBuilder();
        if (Texts.isNotBlank(u.getFiliere())) sub.append(u.getFiliere());
        if (u.getAnneeEtude() > 0) {
            if (sub.length() > 0) sub.append(" · ");
            sub.append("année ").append(u.getAnneeEtude());
        }
        boolean hasSub = Texts.isNotBlank(sub.toString());
        b.sub.setVisibility(hasSub ? View.VISIBLE : View.GONE);
        b.sub.setText(sub);
        b.getRoot().setEnabled(enabled);
        b.getRoot().setClickable(enabled);
        b.getRoot().setOnClickListener(enabled ? v -> onClick.onClick(u) : null);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemDirectoryEntryBinding binding;
        Holder(ItemDirectoryEntryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
