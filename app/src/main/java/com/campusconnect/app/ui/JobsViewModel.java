package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.JobCategory;
import com.campusconnect.app.data.JobOpportunity;
import com.campusconnect.app.data.JobsRepository;
import com.campusconnect.app.data.Texts;
import com.google.android.gms.tasks.Task;
import java.util.ArrayList;
import java.util.List;

public class JobsViewModel extends ViewModel {
    private final JobsRepository repository;

    private final MutableLiveData<String> searchQuery = new MutableLiveData<>("");
    private final MutableLiveData<String> selectedCategory = new MutableLiveData<>(JobCategory.ALL.getLabel());
    private final MutableLiveData<String> selectedContractType = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> bookmarksOnly = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isApplying = new MutableLiveData<>(false);
    private final MutableLiveData<String> applicationSuccessMessage = new MutableLiveData<>(null);
    private final ListenerLiveData<JobOpportunity> jobs;

    public JobsViewModel() {
        this(new JobsRepository());
    }

    public JobsViewModel(JobsRepository repository) {
        this.repository = repository;
        this.jobs = new ListenerLiveData<>(repository::listenJobs);
    }

    public LiveData<String> getSearchQuery() { return searchQuery; }
    public LiveData<String> getSelectedCategory() { return selectedCategory; }
    public LiveData<String> getSelectedContractType() { return selectedContractType; }
    public LiveData<Boolean> getBookmarksOnly() { return bookmarksOnly; }
    public LiveData<Boolean> isApplying() { return isApplying; }
    public LiveData<String> getApplicationSuccessMessage() { return applicationSuccessMessage; }
    public LiveData<List<JobOpportunity>> getJobs() { return jobs; }

    public void onSearchQueryChange(String query) {
        searchQuery.setValue(query);
    }

    public void onCategorySelect(String category) {
        selectedCategory.setValue(category);
    }

    public void onContractTypeSelect(String contractType) {
        String cur = selectedContractType.getValue();
        boolean same = cur == null ? contractType == null : cur.equals(contractType);
        selectedContractType.setValue(same ? null : contractType);
    }

    public void toggleBookmarksOnly() {
        bookmarksOnly.setValue(!bool(bookmarksOnly));
    }


    public void toggleBookmark(String jobId) {
        repository.toggleBookmark(jobId);
    }

    public void applyToJob(String jobId) {
        applyToJob(jobId, "", null);
    }

    public void applyToJob(String jobId, String note) {
        applyToJob(jobId, note, null);
    }

    public void applyToJob(String jobId, Runnable onDone) {
        applyToJob(jobId, "", onDone);
    }

    public void applyToJob(String jobId, String note, Runnable onDone) {
        isApplying.setValue(true);
        Task<Boolean> task;
        try {
            task = repository.applyJobTask(jobId, note);
        } catch (RuntimeException e) {
            isApplying.setValue(false); // comme try/finally : l'indicateur est toujours remis à faux
            throw e;
        }
        task.addOnCompleteListener(t -> {
            try {
                if (t.isSuccessful()) {
                    applicationSuccessMessage.setValue("Votre candidature a été transmise avec succès !");
                    if (onDone != null) onDone.run();
                }
            } finally {
                isApplying.setValue(false);
            }
        });
    }

    public void dismissSuccessMessage() {
        applicationSuccessMessage.setValue(null);
    }

    public void setSuccessMessage(String msg) {
        applicationSuccessMessage.setValue(msg);
    }

    public List<JobOpportunity> filterJobs(List<JobOpportunity> rawList) {
        String query = searchQuery.getValue() == null ? "" : searchQuery.getValue();
        String category = selectedCategory.getValue();
        String contract = selectedContractType.getValue();
        boolean onlyBookmarks = bool(bookmarksOnly);
        List<JobOpportunity> out = new ArrayList<>();
        for (JobOpportunity job : rawList) {
            boolean matchQuery = Texts.isBlank(query)
                    || containsIgnoreCase(job.getTitle(), query)
                    || containsIgnoreCase(job.getCompany(), query)
                    || containsIgnoreCase(job.getLocation(), query)
                    || anyContains(job.getSkills(), query);
            boolean matchCategory = JobCategory.ALL.getLabel().equals(category) || equalsIgnoreCase(job.getCategory(), category);
            boolean matchContract = contract == null || equalsIgnoreCase(job.getContractType(), contract);
            boolean matchBookmark = !onlyBookmarks || job.isBookmarked();
            if (matchQuery && matchCategory && matchContract && matchBookmark) out.add(job);
        }
        return out;
    }

    private static boolean bool(LiveData<Boolean> d) {
        return Boolean.TRUE.equals(d.getValue());
    }

    private static boolean anyContains(List<String> list, String q) {
        if (list == null) return false;
        for (String s : list) if (containsIgnoreCase(s, q)) return true;
        return false;
    }

    /** Équivalent de String.contains(q, ignoreCase = true) de Kotlin (comparaison par regionMatches). */
    static boolean containsIgnoreCase(String s, String q) {
        if (s == null) return false;
        int n = q.length();
        for (int i = 0; i + n <= s.length(); i++) {
            if (s.regionMatches(true, i, q, 0, n)) return true;
        }
        return false;
    }

    static boolean equalsIgnoreCase(String a, String b) {
        return a == null ? b == null : a.equalsIgnoreCase(b);
    }
}
