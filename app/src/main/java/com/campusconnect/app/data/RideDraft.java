package com.campusconnect.app.data;

import java.util.Objects;

public final class RideDraft {
    private final String fromCity;
    private final String toCity;
    private final long departureMillis;
    private final int seats;
    private final int contribution;
    private final String description;
    private final String meetingPoint;
    private final String contact;

    public RideDraft(String fromCity, String toCity, long departureMillis, int seats, int contribution, String description, String meetingPoint, String contact) {
        this.fromCity = fromCity;
        this.toCity = toCity;
        this.departureMillis = departureMillis;
        this.seats = seats;
        this.contribution = contribution;
        this.description = description;
        this.meetingPoint = meetingPoint;
        this.contact = contact;
    }

    public String getFromCity() { return fromCity; }
    public String getToCity() { return toCity; }
    public long getDepartureMillis() { return departureMillis; }
    public int getSeats() { return seats; }
    public int getContribution() { return contribution; }
    public String getDescription() { return description; }
    public String getMeetingPoint() { return meetingPoint; }
    public String getContact() { return contact; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RideDraft that = (RideDraft) o;
        return Objects.equals(fromCity, that.fromCity) && Objects.equals(toCity, that.toCity) && Objects.equals(departureMillis, that.departureMillis) && Objects.equals(seats, that.seats) && Objects.equals(contribution, that.contribution) && Objects.equals(description, that.description) && Objects.equals(meetingPoint, that.meetingPoint) && Objects.equals(contact, that.contact);
    }

    @Override public int hashCode() { return Objects.hash(fromCity, toCity, departureMillis, seats, contribution, description, meetingPoint, contact); }

    @Override public String toString() {
        return "RideDraft(" + "fromCity=" + fromCity + ", " + "toCity=" + toCity + ", " + "departureMillis=" + departureMillis + ", " + "seats=" + seats + ", " + "contribution=" + contribution + ", " + "description=" + description + ", " + "meetingPoint=" + meetingPoint + ", " + "contact=" + contact + ")";
    }
}
