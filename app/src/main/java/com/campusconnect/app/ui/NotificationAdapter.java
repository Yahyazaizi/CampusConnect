package com.campusconnect.app.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.AttrRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.campusconnect.app.R;
import com.campusconnect.app.data.CampusNotification;
import com.campusconnect.app.databinding.ItemNotificationBinding;
import com.campusconnect.app.databinding.ItemNotificationHeaderBinding;
import com.google.android.material.color.MaterialColors;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;

/** Liste des notifications : en-têtes de section + cartes (ancien NotificationCard / SectionHeader). */
final class NotificationAdapter extends ListAdapter<NotificationAdapter.Row, RecyclerView.ViewHolder> {
    interface OnClick { void onClick(CampusNotification notification); }

    /** Ligne de la liste : soit un en-tête (title), soit une notification. */
    static final class Row {
        final String header;
        final CampusNotification notification;
        private Row(String header, CampusNotification notification) { this.header = header; this.notification = notification; }
        static Row header(String title) { return new Row(title, null); }
        static Row of(CampusNotification n) { return new Row(null, n); }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Row)) return false;
            Row r = (Row) o;
            return Objects.equals(header, r.header) && Objects.equals(notification, r.notification);
        }
        @Override public int hashCode() { return Objects.hash(header, notification); }
    }

    private static final int TYPE_HEADER = 0, TYPE_CARD = 1;
    private final OnClick onClick;

    NotificationAdapter(OnClick onClick) {
        super(new DiffUtil.ItemCallback<Row>() {
            @Override public boolean areItemsTheSame(@NonNull Row oldRow, @NonNull Row newRow) {
                if (oldRow.header != null || newRow.header != null) return Objects.equals(oldRow.header, newRow.header);
                return Objects.equals(oldRow.notification.getId(), newRow.notification.getId());   // key = { it.id }
            }
            @Override public boolean areContentsTheSame(@NonNull Row oldRow, @NonNull Row newRow) { return oldRow.equals(newRow); }
        });
        this.onClick = onClick;
    }

    @Override public int getItemViewType(int position) { return getItem(position).header != null ? TYPE_HEADER : TYPE_CARD; }

    @NonNull @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) return new HeaderHolder(ItemNotificationHeaderBinding.inflate(inflater, parent, false));
        return new CardHolder(ItemNotificationBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = getItem(position);
        if (holder instanceof HeaderHolder) ((HeaderHolder) holder).binding.title.setText(row.header);
        else ((CardHolder) holder).bind(row.notification, onClick);
    }

    static final class HeaderHolder extends RecyclerView.ViewHolder {
        final ItemNotificationHeaderBinding binding;
        HeaderHolder(ItemNotificationHeaderBinding b) { super(b.getRoot()); binding = b; }
    }

    static final class CardHolder extends RecyclerView.ViewHolder {
        private final ItemNotificationBinding b;
        /** SimpleDateFormat("HH:mm", Locale.FRANCE) : créé une fois par ligne (le Compose le recréait à chaque recomposition). */
        private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.FRANCE);

        CardHolder(ItemNotificationBinding b) { super(b.getRoot()); this.b = b; }

        private int color(@AttrRes int attr) { return MaterialColors.getColor(itemView, attr); }

        void bind(CampusNotification n, OnClick onClick) {
            Context ctx = itemView.getContext();
            float dp = ctx.getResources().getDisplayMetrics().density;
            boolean unread = !n.isRead();

            // when (notification.type) { … } -> (icône, fond, teinte)
            @DrawableRes int icon;
            int iconBg, iconTint;
            switch (n.getType()) {
                case JOB:
                    icon = R.drawable.ic_work;
                    iconBg = color(com.google.android.material.R.attr.colorTertiaryContainer);
                    iconTint = color(com.google.android.material.R.attr.colorOnTertiaryContainer);
                    break;
                case ANNOUNCEMENT:
                    icon = R.drawable.ic_campaign;
                    iconBg = color(com.google.android.material.R.attr.colorErrorContainer);
                    iconTint = color(com.google.android.material.R.attr.colorOnErrorContainer);
                    break;
                case MESSAGE:
                    icon = R.drawable.ic_chat;
                    iconBg = color(com.google.android.material.R.attr.colorPrimaryContainer);
                    iconTint = color(com.google.android.material.R.attr.colorOnPrimaryContainer);
                    break;
                case EVENT: {
                    icon = R.drawable.ic_event;
                    int gold = ContextCompat.getColor(ctx, R.color.emsi_gold);
                    iconBg = ColorUtils.setAlphaComponent(gold, Math.round(0.2f * 255));   // EmsiGold.copy(alpha = 0.2f)
                    iconTint = gold;
                    break;
                }
                default: // SYSTEM
                    icon = R.drawable.ic_notifications;
                    iconBg = color(com.google.android.material.R.attr.colorSecondaryContainer);
                    iconTint = color(com.google.android.material.R.attr.colorOnSecondaryContainer);
                    break;
            }
            b.iconBg.setBackgroundTintList(ColorStateList.valueOf(iconBg));
            b.icon.setImageResource(icon);
            b.icon.setImageTintList(ColorStateList.valueOf(iconTint));

            // Card : fond primaryContainer à 25 % si non lue, sinon surface ; relief 2 dp / 0 dp ; bordure 1 dp
            int green = ContextCompat.getColor(ctx, R.color.emsi_primary_green);
            if (unread) {
                b.card.setCardBackgroundColor(ColorUtils.setAlphaComponent(
                        color(com.google.android.material.R.attr.colorPrimaryContainer), Math.round(0.25f * 255)));
                b.card.setStrokeColor(ColorUtils.setAlphaComponent(green, Math.round(0.3f * 255)));
            } else {
                b.card.setCardBackgroundColor(color(com.google.android.material.R.attr.colorSurface));
                b.card.setStrokeColor(ColorUtils.setAlphaComponent(
                        color(com.google.android.material.R.attr.colorOutline), Math.round(0.4f * 255)));
            }
            b.card.setStrokeWidth(Math.round(dp));
            b.card.setCardElevation(unread ? 2 * dp : 0f);

            b.title.setText(n.getTitle());
            // FontWeight.Bold si non lue, sinon Medium (poids de titleSmall, déjà porté par le style)
            b.title.setTypeface(unread ? Typeface.DEFAULT_BOLD : Typeface.create("sans-serif-medium", Typeface.NORMAL));
            b.time.setText(timeFmt.format(new Date(n.getTimestamp().getSeconds() * 1000)));
            b.body.setText(n.getBody());
            b.unreadDot.setVisibility(unread ? View.VISIBLE : View.GONE);
            b.card.setOnClickListener(v -> onClick.onClick(n));
        }
    }
}
