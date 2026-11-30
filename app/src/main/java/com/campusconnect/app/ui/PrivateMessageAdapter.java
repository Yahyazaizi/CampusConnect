package com.campusconnect.app.ui;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.campusconnect.app.databinding.ItemLoadOlderBinding;
import com.campusconnect.app.databinding.ItemPrivateMessageBinding;
import com.google.android.material.color.MaterialColors;
import java.util.Objects;

/**
 * Liste inversée (index 0 = message le plus récent, avec LinearLayoutManager.setReverseLayout(true)).
 * Une ligne = un message (avec éventuellement un séparateur de jour au-dessus) ou le pied « messages précédents ».
 */
final class PrivateMessageAdapter extends ListAdapter<PrivateMessageAdapter.Row, RecyclerView.ViewHolder> {
    private static final int TYPE_MESSAGE = 0;
    private static final int TYPE_OLDER = 1;

    /** Ligne affichable, calculée par le fragment. {@code key} = id du message, ou « older ». */
    static final class Row {
        final String key;
        final boolean older;
        @Nullable final String daySeparator;
        final String text;
        final String time;
        final boolean mine;
        final boolean loadingOlder;

        private Row(String key, boolean older, @Nullable String daySeparator, String text, String time, boolean mine, boolean loadingOlder) {
            this.key = key; this.older = older; this.daySeparator = daySeparator; this.text = text; this.time = time;
            this.mine = mine; this.loadingOlder = loadingOlder;
        }

        static Row message(String id, @Nullable String daySeparator, String text, String time, boolean mine) {
            return new Row(id, false, daySeparator, text, time, mine, false);
        }

        static Row olderFooter(boolean loadingOlder) {
            return new Row("older", true, null, "", "", false, loadingOlder);
        }

        boolean sameContent(Row o) {
            return older == o.older && Objects.equals(daySeparator, o.daySeparator) && text.equals(o.text)
                    && time.equals(o.time) && mine == o.mine && loadingOlder == o.loadingOlder;
        }
    }

    interface OnLoadOlder { void loadOlder(); }

    private final OnLoadOlder onLoadOlder;

    PrivateMessageAdapter(OnLoadOlder onLoadOlder) {
        super(new DiffUtil.ItemCallback<Row>() {
            @Override public boolean areItemsTheSame(@NonNull Row x, @NonNull Row y) { return x.key.equals(y.key); }
            @Override public boolean areContentsTheSame(@NonNull Row x, @NonNull Row y) { return x.sameContent(y); }
        });
        this.onLoadOlder = onLoadOlder;
    }

    @Override public int getItemViewType(int position) { return getItem(position).older ? TYPE_OLDER : TYPE_MESSAGE; }

    @NonNull @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_OLDER) return new OlderHolder(ItemLoadOlderBinding.inflate(inflater, parent, false));
        return new MessageHolder(ItemPrivateMessageBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = getItem(position);
        if (holder instanceof OlderHolder) {
            ItemLoadOlderBinding b = ((OlderHolder) holder).binding;
            b.progress.setVisibility(row.loadingOlder ? View.VISIBLE : View.GONE);
            b.button.setVisibility(row.loadingOlder ? View.GONE : View.VISIBLE);
            b.button.setOnClickListener(v -> onLoadOlder.loadOlder());
            // Atteint en remontant (LaunchedEffect(Unit) { vm.loadOlder() }) : on charge la page suivante automatiquement.
            if (!row.loadingOlder) b.getRoot().post(onLoadOlder::loadOlder);
            return;
        }
        ItemPrivateMessageBinding b = ((MessageHolder) holder).binding;
        b.daySeparator.setVisibility(row.daySeparator != null ? View.VISIBLE : View.GONE);
        b.daySeparator.setText(row.daySeparator == null ? "" : row.daySeparator);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) b.bubble.getLayoutParams();
        lp.gravity = row.mine ? Gravity.END : Gravity.START;
        b.bubble.setLayoutParams(lp);
        b.bubble.setCardBackgroundColor(MaterialColors.getColor(b.bubble,
                row.mine ? com.google.android.material.R.attr.colorPrimaryContainer : com.google.android.material.R.attr.colorSurfaceVariant));
        b.text.setText(row.text);
        b.time.setVisibility(row.time.isEmpty() ? View.GONE : View.VISIBLE);
        b.time.setText(row.time);
    }

    static final class MessageHolder extends RecyclerView.ViewHolder {
        final ItemPrivateMessageBinding binding;
        MessageHolder(ItemPrivateMessageBinding binding) { super(binding.getRoot()); this.binding = binding; }
    }

    static final class OlderHolder extends RecyclerView.ViewHolder {
        final ItemLoadOlderBinding binding;
        OlderHolder(ItemLoadOlderBinding binding) { super(binding.getRoot()); this.binding = binding; }
    }
}
