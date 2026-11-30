package com.campusconnect.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.campusconnect.app.data.EventParticipant;
import com.campusconnect.app.data.ParticipantEngine;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.ItemParticipantBinding;
import com.google.android.material.color.MaterialColors;
import java.util.Objects;

final class ParticipantAdapter extends ListAdapter<EventParticipant, ParticipantAdapter.Holder> {
    ParticipantAdapter() {
        super(new DiffUtil.ItemCallback<EventParticipant>() {
            @Override public boolean areItemsTheSame(@NonNull EventParticipant a, @NonNull EventParticipant b) {
                return Objects.equals(a.getId(), b.getId());
            }
            @Override public boolean areContentsTheSame(@NonNull EventParticipant a, @NonNull EventParticipant b) {
                return Objects.equals(a.getUserName(), b.getUserName()) && Objects.equals(a.getStatus(), b.getStatus())
                        && Objects.equals(a.getRegisteredAt(), b.getRegisteredAt())
                        && Objects.equals(a.getCancelledAt(), b.getCancelledAt())
                        && Objects.equals(a.getAttendedAt(), b.getAttendedAt());
            }
        });
    }

    @NonNull @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemParticipantBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        EventParticipant p = getItem(position);
        ItemParticipantBinding b = holder.binding;
        String label;
        int color;
        if (ParticipantEngine.isPresent(p)) {
            label = "Présent à " + EventUi.formatHour(p.getAttendedAt().toDate().getTime());
            color = EventUi.SUCCESS_GREEN;
        } else if (ParticipantEngine.isActive(p)) {
            label = "Absent";
            color = EventUi.WARNING_ORANGE;
        } else {
            label = "Annulé";
            color = MaterialColors.getColor(b.getRoot(), com.google.android.material.R.attr.colorOnSurfaceVariant);
        }
        b.name.setText(Texts.isBlank(p.getUserName()) ? "Participant" : p.getUserName());
        if (p.getRegisteredAt() != null) {
            b.registered.setVisibility(View.VISIBLE);
            b.registered.setText("Inscrit le " + EventUi.formatEventDate(p.getRegisteredAt().toDate().getTime()));
        } else {
            b.registered.setVisibility(View.GONE);
        }
        EventUi.bindStatusChip(b.status, label, color);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemParticipantBinding binding;
        Holder(ItemParticipantBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
