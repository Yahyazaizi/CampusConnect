package com.campusconnect.app.data;

import java.util.List;
import java.util.Objects;

public final class RideOverview {
    private final String title;
    private final String status;
    private final List<Tuple3<String, String, Long>> requests;

    public RideOverview(String title, String status, List<Tuple3<String, String, Long>> requests) {
        this.title = title;
        this.status = status;
        this.requests = requests;
    }

    public String getTitle() { return title; }
    public String getStatus() { return status; }
    public List<Tuple3<String, String, Long>> getRequests() { return requests; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RideOverview that = (RideOverview) o;
        return Objects.equals(title, that.title) && Objects.equals(status, that.status) && Objects.equals(requests, that.requests);
    }

    @Override public int hashCode() { return Objects.hash(title, status, requests); }

    @Override public String toString() {
        return "RideOverview(" + "title=" + title + ", " + "status=" + status + ", " + "requests=" + requests + ")";
    }
}
