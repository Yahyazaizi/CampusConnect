package com.campusconnect.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.campusconnect.app.R;
import com.campusconnect.app.data.Event;
import com.campusconnect.app.data.EventEngine;
import com.campusconnect.app.data.EventPhase;
import com.campusconnect.app.data.EventRegistration;
import com.campusconnect.app.data.RegistrationStatus;
import com.campusconnect.app.databinding.ItemEventBinding;
import com.campusconnect.app.databinding.ItemEventEmptyBinding;
import com.campusconnect.app.databinding.ItemEventHistoryBinding;
import com.google.android.material.color.MaterialColors;
import java.util.Objects;

/** Lignes de l'écran Événements : message vide, carte d'événement (EventCard), carte d'historique (HistoryList). */
final class EventsAdapter extends ListAdapter<EventsAdapter.Row, RecyclerView.ViewHolder> {
    interface OnOpen { void open(String eventId); }

    static final class Row {
        static final int EMPTY = 0, EVENT = 1, HISTORY = 2;
        final int kind;
        final String id;                         // clé stable (key = { it.id })
        final String emptyText;
        final Event event;
        final EventRegistration registration;    // EVENT : inscription éventuelle ; HISTORY : l'inscription
        final boolean live;                      // HISTORY : l'événement existe encore (carte activée)
        final String historyLabel;
        final long now;

        private Row(int kind, String id, String emptyText, Event event, EventRegistration registration, boolean live, String historyLabel, long now) {
            this.kind = kind; this.id = id; this.emptyText = emptyText; this.event = event;
            this.registration = registration; this.live = live; this.historyLabel = historyLabel; this.now = now;
        }
        static Row empty(String text) { return new Row(EMPTY, "__empty__", text, null, null, false, null, 0L); }
        static Row event(Event e, @Nullable EventRegistration reg, long now) { return new Row(EVENT, e.getId(), null, e, reg, false, null, now); }
        static Row history(EventRegistration r, boolean live, String label) { return new Row(HISTORY, r.getId(), null, null, r, live, label, 0L); }

        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Row)) return false;
            Row r = (Row) o;
            return kind == r.kind && live == r.live && now == r.now && Objects.equals(id, r.id) && Objects.equals(emptyText, r.emptyText)
                    && Objects.equals(event, r.event) && Objects.equals(registration, r.registration) && Objects.equals(historyLabel, r.historyLabel);
        }
        @Override public int hashCode() { return Objects.hash(kind, id, emptyText, event, registration, live, historyLabel, now); }
    }

    private final OnOpen onOpen;

    EventsAdapter(OnOpen onOpen) {
        super(new DiffUtil.ItemCallback<Row>() {
            @Override public boolean areItemsTheSame(@NonNull Row oldRow, @NonNull Row newRow) {
                return oldRow.kind == newRow.kind && Objects.equals(oldRow.id, newRow.id);
            }
            @Override public boolean areContentsTheSame(@NonNull Row oldRow, @NonNull Row newRow) { return oldRow.equals(newRow); }
        });
        this.onOpen = onOpen;
    }

    @Override public int getItemViewType(int position) { return getItem(position).kind; }

    @NonNull @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case Row.EMPTY: return new EmptyHolder(ItemEventEmptyBinding.inflate(inflater, parent, false));
            case Row.EVENT: return new EventHolder(ItemEventBinding.inflate(inflater, parent, false));
            default: return new HistoryHolder(ItemEventHistoryBinding.inflate(inflater, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = getItem(position);
        if (holder instanceof EmptyHolder) ((EmptyHolder) holder).binding.text.setText(row.emptyText);
        else if (holder instanceof EventHolder) ((EventHolder) holder).bind(row, onOpen);
        else ((HistoryHolder) holder).bind(row, onOpen);
    }

    static final class EmptyHolder extends RecyclerView.ViewHolder {
        final ItemEventEmptyBinding binding;
        EmptyHolder(ItemEventEmptyBinding b) { super(b.getRoot()); binding = b; }
    }

    static final class EventHolder extends RecyclerView.ViewHolder {
        private final ItemEventBinding b;
        EventHolder(ItemEventBinding b) { super(b.getRoot()); this.b = b; }

        void bind(Row row, OnOpen onOpen) {
            Event e = row.event;
            EventRegistration reg = row.registration;
            long now = row.now;
            View v = itemView;
            // val badge = when { … } : (texte, couleur) ou aucun
            String text = null;
            int color = 0;
            if (EventEngine.hasAttended(reg)) { text = v.getContext().getString(R.string.events_badge_attended); color = EventUi.SUCCESS_GREEN; }
            else if (EventEngine.isRegistered(reg)) { text = v.getContext().getString(R.string.events_badge_registered); color = EventUi.SUCCESS_GREEN; }
            else if (EventEngine.phase(e, now) == EventPhase.PAST) {
                text = v.getContext().getString(R.string.events_badge_over);
                color = MaterialColors.getColor(v, com.google.android.material.R.attr.colorOnSurfaceVariant);
            } else if (EventEngine.isFull(e)) {
                text = v.getContext().getString(R.string.events_badge_full);
                color = MaterialColors.getColor(v, androidx.appcompat.R.attr.colorError);
            } else if (EventEngine.phase(e, now) == EventPhase.ONGOING) { text = v.getContext().getString(R.string.events_badge_ongoing); color = EventUi.WARNING_ORANGE; }

            b.title.setText(e.getTitle());
            if (text == null) b.badge.setVisibility(View.GONE);
            else { b.badge.setVisibility(View.VISIBLE); EventUi.bindStatusChip(b.badge, text, color); }
            b.date.setText(EventUi.formatEventDate(EventEngine.startMillis(e)));
            boolean hasLocation = !e.getLocation().trim().isEmpty();            // isNotBlank()
            b.location.setVisibility(hasLocation ? View.VISIBLE : View.GONE);
            if (hasLocation) b.location.setText(v.getContext().getString(R.string.events_location_fmt, e.getLocation()));
            Integer left = EventEngine.seatsLeft(e);
            b.capacity.setText(EventEngine.capacityLabel(e)
                    + (left != null ? v.getContext().getString(R.string.events_seats_left_fmt, left) : ""));
            b.card.setOnClickListener(x -> onOpen.open(e.getId()));
        }
    }

    static final class HistoryHolder extends RecyclerView.ViewHolder {
        private static final float DISABLED_ALPHA = 0.38f;   // contenu d'une Card désactivée (M3)
        private final ItemEventHistoryBinding b;
        HistoryHolder(ItemEventHistoryBinding b) { super(b.getRoot()); this.b = b; }

        void bind(Row row, OnOpen onOpen) {
            EventRegistration r = row.registration;
            View v = itemView;
            android.content.Context ctx = v.getContext();
            String label = row.historyLabel;
            int color;
            if (ctx.getString(R.string.events_badge_attended).equals(label)) color = EventUi.SUCCESS_GREEN;
            else if (ctx.getString(R.string.events_history_absent).equals(label)) color = MaterialColors.getColor(v, androidx.appcompat.R.attr.colorError);
            else if (ctx.getString(R.string.events_badge_registered).equals(label)) color = MaterialColors.getColor(v, androidx.appcompat.R.attr.colorPrimary);
            else color = MaterialColors.getColor(v, com.google.android.material.R.attr.colorOnSurfaceVariant);

            String title = r.getEventTitle();
            b.title.setText(title == null || title.trim().isEmpty() ? ctx.getString(R.string.events_untitled) : title);   // ifBlank
            EventUi.bindStatusChip(b.badge, label, color);

            if (r.getEventDate() != null) {
                b.date.setVisibility(View.VISIBLE);
                b.date.setText(EventUi.formatEventDate(r.getEventDate().toDate().getTime()));
            } else b.date.setVisibility(View.GONE);
            String loc = r.getEventLocation();
            boolean hasLocation = loc != null && !loc.trim().isEmpty();
            b.location.setVisibility(hasLocation ? View.VISIBLE : View.GONE);
            if (hasLocation) b.location.setText(ctx.getString(R.string.events_location_fmt, loc));
            boolean checkedIn = r.getAttendedAt() != null && RegistrationStatus.REGISTERED.equals(r.getStatus());
            b.attended.setVisibility(checkedIn ? View.VISIBLE : View.GONE);
            if (checkedIn) b.attended.setText(ctx.getString(R.string.events_checked_in_fmt, EventUi.formatHour(r.getAttendedAt().toDate().getTime())));

            // Card(enabled = live != null)
            b.card.setEnabled(row.live);
            b.card.setClickable(row.live);
            float a = row.live ? 1f : DISABLED_ALPHA;
            b.title.setAlpha(a); b.date.setAlpha(a); b.location.setAlpha(a); b.attended.setAlpha(a);
            b.card.setOnClickListener(row.live ? x -> onOpen.open(r.getId()) : null);
        }
    }
}
