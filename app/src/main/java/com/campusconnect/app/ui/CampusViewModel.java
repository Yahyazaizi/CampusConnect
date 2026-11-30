package com.campusconnect.app.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.campusconnect.app.data.Announcement;
import com.campusconnect.app.data.ApiErrorKind;
import com.campusconnect.app.data.ApiResult;
import com.campusconnect.app.data.CampusRepository;
import com.campusconnect.app.data.NewsItem;
import com.campusconnect.app.data.NewsMapping;
import com.campusconnect.app.data.NewsRepository;
import com.campusconnect.app.data.Ride;
import com.campusconnect.app.data.ScheduleItem;
import com.campusconnect.app.data.TaskUtils;
import com.google.android.gms.tasks.Task;
import java.util.Collections;
import java.util.List;

public class CampusViewModel extends ViewModel {
    private final CampusRepository repo;
    private final NewsRepository newsRepo;

    private final ListenerLiveData<Announcement> announcements;
    private final ListenerLiveData<ScheduleItem> schedule;
    private final ListenerLiveData<Ride> rides;
    private final MutableLiveData<String> rideMessage = new MutableLiveData<>(null);
    private final MutableLiveData<List<NewsItem>> news = new MutableLiveData<>(Collections.<NewsItem>emptyList());
    private final MutableLiveData<String> newsError = new MutableLiveData<>(null);

    public CampusViewModel() {
        this(new CampusRepository());
    }

    public CampusViewModel(CampusRepository repo) {
        this(repo, new NewsRepository());
    }

    public CampusViewModel(CampusRepository repo, NewsRepository newsRepo) {
        this.repo = repo;
        this.newsRepo = newsRepo;
        this.announcements = new ListenerLiveData<>(repo::listenAnnouncements);
        this.schedule = new ListenerLiveData<>(repo::listenSchedule);
        this.rides = new ListenerLiveData<>(repo::listenRides);
        loadNews();
    }

    public LiveData<List<Announcement>> getAnnouncements() { return announcements; }
    public LiveData<List<ScheduleItem>> getSchedule() { return schedule; }
    public LiveData<List<Ride>> getRides() { return rides; }
    public LiveData<String> getRideMessage() { return rideMessage; }
    public LiveData<List<NewsItem>> getNews() { return news; }
    public LiveData<String> getNewsError() { return newsError; }

    /** Appel réseau bloquant (Java) : exécuté hors thread principal, résultat publié sur le thread principal. */
    public void loadNews() {
        TaskUtils.IO.execute(() -> applyNews(newsRepo.load()));
    }

    void applyNews(ApiResult<NewsMapping> r) {
        if (r instanceof ApiResult.Success) {
            news.postValue(((NewsMapping) ((ApiResult.Success<?>) r).getValue()).getItems());
            newsError.postValue(null);
        } else if (r instanceof ApiResult.Failure) {
            com.campusconnect.app.data.ApiError e = ((ApiResult.Failure<?>) r).getError();
            newsError.postValue(e.getKind() == ApiErrorKind.NOT_CONFIGURED ? null : e.getMessage());
        }
    }

    public String getUid() {
        return repo.currentUid();
    }

    public void joinRide(String id) {
        rideMessage.setValue("Envoi de la demande...");
        run(() -> repo.joinRideTask(id), "Demande envoyée au conducteur.", "Impossible d'envoyer la demande.");
    }

    public void createRide(String from, String to, long departureAtMillis, int seats) {
        rideMessage.setValue("Publication en cours...");
        run(() -> repo.createRideTask(from, to, departureAtMillis, seats), "Trajet publié.", "Impossible de publier le trajet.");
    }

    public void clearRideMessage() {
        rideMessage.setValue(null);
    }

    private interface TaskFactory { Task<?> start(); }

    /** Équivalent de runCatching { repo.xxx() }.onSuccess{…}.onFailure{ message ?: défaut }. */
    private void run(TaskFactory factory, String success, String fallback) {
        Task<?> task;
        try {
            task = factory.start();
        } catch (RuntimeException e) {
            rideMessage.setValue(e.getMessage() != null ? e.getMessage() : fallback);
            return;
        }
        task.addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                rideMessage.setValue(success);
            } else {
                Exception e = t.getException();
                rideMessage.setValue(e != null && e.getMessage() != null ? e.getMessage() : fallback);
            }
        });
    }
}
