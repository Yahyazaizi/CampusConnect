package com.campusconnect.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.campusconnect.app.R;
import com.campusconnect.app.data.JobOpportunity;
import com.campusconnect.app.databinding.ItemJobBinding;
import com.google.android.material.color.MaterialColors;
import java.util.Objects;

/** Liste des offres (≈ LazyColumn(items(filteredJobs, key = id)) + JobOpportunityCard). */
final class JobAdapter extends ListAdapter<JobOpportunity, JobAdapter.Holder> {
    interface Listener {
        void onOpen(String id);
        void onBookmark(String id);
    }

    private final Listener listener;

    JobAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<JobOpportunity>() {
            @Override public boolean areItemsTheSame(@NonNull JobOpportunity a, @NonNull JobOpportunity b) { return Objects.equals(a.getId(), b.getId()); }
            @Override public boolean areContentsTheSame(@NonNull JobOpportunity a, @NonNull JobOpportunity b) { return a.equals(b); }
        });
        this.listener = listener;
    }

    @NonNull @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemJobBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        final JobOpportunity job = getItem(position);
        ItemJobBinding b = h.b;
        Context c = b.getRoot().getContext();
        int outline = MaterialColors.getColor(b.getRoot(), com.google.android.material.R.attr.colorOutline);
        int onSurfaceVariant = MaterialColors.getColor(b.getRoot(), com.google.android.material.R.attr.colorOnSurfaceVariant);
        int primaryContainer = MaterialColors.getColor(b.getRoot(), com.google.android.material.R.attr.colorPrimaryContainer);
        int surfaceVariant = MaterialColors.getColor(b.getRoot(), com.google.android.material.R.attr.colorSurfaceVariant);
        int green = JobUi.green(c);

        b.card.setStrokeColor(androidx.core.graphics.ColorUtils.setAlphaComponent(outline, 77));   // outline 30 %
        b.card.setOnClickListener(v -> listener.onOpen(job.getId()));
        JobUi.roundedBackground(b.logo, primaryContainer, 1f, 12);
        b.logoIcon.setContentDescription(job.getCompany());
        b.title.setText(job.getTitle());
        b.company.setText(job.getCompany());

        b.bookmark.setImageResource(job.isBookmarked() ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_border);
        b.bookmark.setColorFilter(job.isBookmarked() ? JobUi.gold(c) : outline);
        b.bookmark.setOnClickListener(v -> listener.onBookmark(job.getId()));

        JobUi.roundedBackground(b.locationChip, surfaceVariant, 1f, 8);
        b.location.setText(job.getLocation());
        JobUi.roundedBackground(b.contract, green, 0.12f, 8);
        b.contract.setText(job.getContractType());
        b.applied.setVisibility(job.isApplied() ? View.VISIBLE : View.GONE);
        if (job.isApplied()) JobUi.roundedBackground(b.applied, JobUi.APPLIED_BG, 0.15f, 8);

        b.description.setText(job.getDescription());

        // Compétences requises (tags)
        boolean hasSkills = job.getSkills() != null && !job.getSkills().isEmpty();
        b.skillsScroll.setVisibility(hasSkills ? View.VISIBLE : View.GONE);
        b.skills.removeAllViews();
        if (hasSkills) {
            for (String skill : job.getSkills()) {
                TextView tag = new TextView(c);
                tag.setTextAppearance(R.style.TextAppearance_Campus_LabelSmall);
                tag.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10f);
                tag.setTextColor(onSurfaceVariant);
                float d = c.getResources().getDisplayMetrics().density;
                tag.setPadding(Math.round(6 * d), Math.round(2 * d), Math.round(6 * d), Math.round(2 * d));
                JobUi.roundedBackground(tag, surfaceVariant, 0.7f, 6);
                tag.setText(skill);
                ViewGroup.MarginLayoutParams lp = new ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd(Math.round(6 * d));
                b.skills.addView(tag, lp);
            }
        }
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemJobBinding b;
        Holder(ItemJobBinding b) { super(b.getRoot()); this.b = b; }
    }
}
