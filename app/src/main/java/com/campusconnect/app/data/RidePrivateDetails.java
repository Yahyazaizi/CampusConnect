package com.campusconnect.app.data;

import java.util.Objects;

/** Coordonnées privées d'un trajet. */
public final class RidePrivateDetails {
    private String meetingPoint;
    private String contact;

    public RidePrivateDetails() {
        this.meetingPoint = "";
        this.contact = "";
    }

    public RidePrivateDetails(String meetingPoint, String contact) {
        this.meetingPoint = meetingPoint;
        this.contact = contact;
    }

    public String getMeetingPoint() { return meetingPoint; }
    public void setMeetingPoint(String meetingPoint) { this.meetingPoint = meetingPoint; }
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RidePrivateDetails that = (RidePrivateDetails) o;
        return Objects.equals(meetingPoint, that.meetingPoint) && Objects.equals(contact, that.contact);
    }

    @Override public int hashCode() { return Objects.hash(meetingPoint, contact); }

    @Override public String toString() {
        return "RidePrivateDetails(" + "meetingPoint=" + meetingPoint + ", " + "contact=" + contact + ")";
    }
}
