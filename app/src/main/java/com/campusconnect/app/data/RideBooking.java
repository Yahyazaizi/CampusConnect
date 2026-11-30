package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Mes réservations (users/{uid}/rideBookings/{rideId}). */
public final class RideBooking {
    @DocumentId private String id;
    private String driverName;
    private String fromCity;
    private String toCity;
    @Nullable private Timestamp departureAt;
    private int contribution;
    private int seats;
    private String status;
    private String rideStatus;
    @Nullable private Timestamp requestedAt;
    @Nullable private Timestamp decidedAt;

    public RideBooking() {
        this.id = "";
        this.driverName = "";
        this.fromCity = "";
        this.toCity = "";
        this.departureAt = null;
        this.contribution = 0;
        this.seats = 1;
        this.status = RequestStatus.PENDING;
        this.rideStatus = RideStatus.OPEN;
        this.requestedAt = null;
        this.decidedAt = null;
    }

    public RideBooking(String id, String driverName, String fromCity, String toCity, @Nullable Timestamp departureAt, int contribution, int seats, String status, String rideStatus, @Nullable Timestamp requestedAt, @Nullable Timestamp decidedAt) {
        this.id = id;
        this.driverName = driverName;
        this.fromCity = fromCity;
        this.toCity = toCity;
        this.departureAt = departureAt;
        this.contribution = contribution;
        this.seats = seats;
        this.status = status;
        this.rideStatus = rideStatus;
        this.requestedAt = requestedAt;
        this.decidedAt = decidedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }
    public String getFromCity() { return fromCity; }
    public void setFromCity(String fromCity) { this.fromCity = fromCity; }
    public String getToCity() { return toCity; }
    public void setToCity(String toCity) { this.toCity = toCity; }
    @Nullable public Timestamp getDepartureAt() { return departureAt; }
    public void setDepartureAt(@Nullable Timestamp departureAt) { this.departureAt = departureAt; }
    public int getContribution() { return contribution; }
    public void setContribution(int contribution) { this.contribution = contribution; }
    public int getSeats() { return seats; }
    public void setSeats(int seats) { this.seats = seats; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRideStatus() { return rideStatus; }
    public void setRideStatus(String rideStatus) { this.rideStatus = rideStatus; }
    @Nullable public Timestamp getRequestedAt() { return requestedAt; }
    public void setRequestedAt(@Nullable Timestamp requestedAt) { this.requestedAt = requestedAt; }
    @Nullable public Timestamp getDecidedAt() { return decidedAt; }
    public void setDecidedAt(@Nullable Timestamp decidedAt) { this.decidedAt = decidedAt; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RideBooking that = (RideBooking) o;
        return Objects.equals(id, that.id) && Objects.equals(driverName, that.driverName) && Objects.equals(fromCity, that.fromCity) && Objects.equals(toCity, that.toCity) && Objects.equals(departureAt, that.departureAt) && Objects.equals(contribution, that.contribution) && Objects.equals(seats, that.seats) && Objects.equals(status, that.status) && Objects.equals(rideStatus, that.rideStatus) && Objects.equals(requestedAt, that.requestedAt) && Objects.equals(decidedAt, that.decidedAt);
    }

    @Override public int hashCode() { return Objects.hash(id, driverName, fromCity, toCity, departureAt, contribution, seats, status, rideStatus, requestedAt, decidedAt); }

    @Override public String toString() {
        return "RideBooking(" + "id=" + id + ", " + "driverName=" + driverName + ", " + "fromCity=" + fromCity + ", " + "toCity=" + toCity + ", " + "departureAt=" + departureAt + ", " + "contribution=" + contribution + ", " + "seats=" + seats + ", " + "status=" + status + ", " + "rideStatus=" + rideStatus + ", " + "requestedAt=" + requestedAt + ", " + "decidedAt=" + decidedAt + ")";
    }
}
