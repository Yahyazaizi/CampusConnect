package com.campusconnect.app.ui;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LifecycleOwner;
import com.campusconnect.app.R;
import com.campusconnect.app.data.JobOpportunity;
import com.campusconnect.app.data.Texts;
import com.campusconnect.app.databinding.FragmentJobDetailBinding;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.Collections;
import java.util.List;

/** Détail d'une offre : description, prérequis, compétences, candidature (ancien JobDetailScreen.kt). Argument : « id » (route job_detail/{id}). */
public class JobDetailFragment extends Fragment {
    public static final String ARG_JOB_ID = "id";

    private FragmentJobDetailBinding binding;
    private JobsViewModel vm;
    private String jobId = "";
    private Dialog applyDialog;       // showApplyDialog
    private Dialog successDialog;     // applicationSuccessMessage

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentJobDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = SessionViewModels.get(this, "jobs", JobsViewModel.class);
        jobId = requireArguments().getString(ARG_JOB_ID, "");
        binding.back.setOnClickListener(v -> Routes.back(v));
        binding.notFoundBack.setOnClickListener(v -> Routes.back(v));
        binding.apply.setOnClickListener(v -> showApplyDialog());

        LifecycleOwner owner = getViewLifecycleOwner();
        vm.getJobs().observe(owner, x -> render());
        vm.isApplying().observe(owner, x -> render());
        vm.getApplicationSuccessMessage().observe(owner, x -> renderSuccess());
        render();
        renderSuccess();
    }

    @Override
    public void onDestroyView() {
        if (applyDialog != null) { applyDialog.dismiss(); applyDialog = null; }
        if (successDialog != null) { successDialog.setOnDismissListener(null); successDialog.dismiss(); successDialog = null; }
        binding = null;
        super.onDestroyView();
    }

    private JobOpportunity currentJob() {
        List<JobOpportunity> jobs = vm.getJobs().getValue();
        if (jobs == null) jobs = Collections.emptyList();
        for (JobOpportunity j : jobs) if (j.getId().equals(jobId)) return j;
        return null;
    }

    private void render() {
        if (binding == null) return;
        final JobOpportunity job = currentJob();
        boolean applying = Boolean.TRUE.equals(vm.isApplying().getValue());
        boolean found = job != null;
        binding.notFound.setVisibility(found ? View.GONE : View.VISIBLE);
        binding.content.setVisibility(found ? View.VISIBLE : View.GONE);
        binding.applyBar.setVisibility(found ? View.VISIBLE : View.GONE);
        if (!found) return;

        Context c = requireContext();
        int green = JobUi.green(c);
        int gold = JobUi.gold(c);
        int surfaceVariant = MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorSurfaceVariant);
        int onSurface = MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorOnSurface);
        int onSurfaceVariant = MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorOnSurfaceVariant);

        binding.bookmark.setImageResource(job.isBookmarked() ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_border);
        binding.bookmark.setColorFilter(job.isBookmarked() ? gold : onSurface);
        binding.bookmark.setOnClickListener(v -> vm.toggleBookmark(job.getId()));

        JobUi.roundedBackground(binding.logo, MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorPrimaryContainer), 1f, 16);
        binding.logoIcon.setContentDescription(job.getCompany());
        binding.title.setText(job.getTitle());
        binding.company.setText(job.getCompany());

        JobUi.roundedBackground(binding.locationChip, surfaceVariant, 1f, 10);
        binding.location.setText(job.getLocation());
        JobUi.roundedBackground(binding.contract, green, 0.12f, 10);
        binding.contract.setText(job.getContractType());
        boolean hasSalary = Texts.isNotBlank(job.getSalary());
        binding.salaryChip.setVisibility(hasSalary ? View.VISIBLE : View.GONE);
        if (hasSalary) {
            JobUi.roundedBackground(binding.salaryChip, gold, 0.15f, 10);
            binding.salary.setText(job.getSalary());
        }
        binding.description.setText(job.getDescription());

        List<String> reqs = job.getRequirements();
        boolean hasReqs = reqs != null && !reqs.isEmpty();
        binding.requirementsBlock.setVisibility(hasReqs ? View.VISIBLE : View.GONE);
        binding.requirements.removeAllViews();
        float d = c.getResources().getDisplayMetrics().density;
        if (hasReqs) {
            for (String req : reqs) {
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, Math.round(4 * d), 0, Math.round(4 * d));
                View dot = new View(c);
                JobUi.circleBackground(dot, green, 1f);
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(Math.round(6 * d), Math.round(6 * d));
                dotLp.topMargin = Math.round(6 * d);
                row.addView(dot, dotLp);
                TextView text = new TextView(c);
                text.setTextAppearance(R.style.TextAppearance_Campus_BodyMedium);
                text.setTextColor(onSurfaceVariant);
                text.setText(req);
                LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                textLp.setMarginStart(Math.round(8 * d));
                row.addView(text, textLp);
                binding.requirements.addView(row);
            }
        }
        List<String> skills = job.getSkills();
        boolean hasSkills = skills != null && !skills.isEmpty();
        binding.skillsBlock.setVisibility(hasSkills ? View.VISIBLE : View.GONE);
        binding.skills.removeAllViews();
        if (hasSkills) {
            for (String skill : skills) {
                TextView tag = new TextView(c);
                tag.setTextAppearance(R.style.TextAppearance_Campus_LabelMedium);
                tag.setTextColor(onSurfaceVariant);
                tag.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
                tag.setPadding(Math.round(10 * d), Math.round(6 * d), Math.round(10 * d), Math.round(6 * d));
                JobUi.roundedBackground(tag, surfaceVariant, 1f, 8);
                tag.setText(skill);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMarginEnd(Math.round(8 * d));
                binding.skills.addView(tag, lp);
            }
        }

        // Bouton « Postuler » : spinner / « Candidature envoyée » (désactivé) / « Postuler maintenant »
        binding.apply.setEnabled(!job.isApplied() && !applying);
        binding.applyProgress.setVisibility(applying ? View.VISIBLE : View.GONE);
        if (applying) {
            binding.apply.setText("");
            binding.apply.setIcon(null);
        } else if (job.isApplied()) {
            binding.apply.setText(R.string.jobs_applied);
            binding.apply.setIconResource(R.drawable.ic_check_circle);
        } else {
            binding.apply.setText(R.string.job_apply_now);
            binding.apply.setIcon(null);
        }
    }

    private void showApplyDialog() {
        final JobOpportunity job = currentJob();
        if (job == null) return;
        if (applyDialog != null) applyDialog.dismiss();
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.job_confirm_title)
                .setMessage(getString(R.string.job_confirm_msg_fmt, job.getCompany(), job.getTitle()))
                .setPositiveButton(R.string.job_confirm, (dialog, which) ->
                        vm.applyToJob(job.getId(), () -> vm.setSuccessMessage(getString(R.string.job_success_msg_fmt, job.getCompany()))))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(JobUi.green(requireContext()));
        applyDialog = d;
    }

    /** applicationSuccessMessage?.let { AlertDialog(...) } : affiché tant que le message existe. */
    private void renderSuccess() {
        if (binding == null) return;
        String msg = vm.getApplicationSuccessMessage().getValue();
        if (msg == null) {
            if (successDialog != null) { successDialog.setOnDismissListener(null); successDialog.dismiss(); successDialog = null; }
            return;
        }
        if (successDialog != null) return;
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.job_success_title)
                .setMessage(msg)
                .setPositiveButton(R.string.job_success_ok, null)
                .setOnDismissListener(x -> { successDialog = null; vm.dismissSuccessMessage(); })
                .show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(JobUi.green(requireContext()));
        successDialog = d;
    }
}
