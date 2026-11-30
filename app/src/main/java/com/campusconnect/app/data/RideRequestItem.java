package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Demande reçue par un conducteur. */
public final class RideRequestItem {
    @DocumentId private String id;
    private String rideId;
    private String passengerId;
    private String passengerName;
    private String passengerFiliere;
    private int seats;
    private String message;
    private String status;
    private String fromCity;
    private String toCity;
    @Nullable private Timestamp departureAt;
    @Nullable private Timestamp createdAt;
    @Nullable private Timestamp decidedAt;

    public RideRequestItem() {
        this.id = "";
        this.rideId = "";
        this.passengerId = "";
        this.passengerName = "";
        this.passengerFiliere = "";
        this.seats = 1;
        this.message = "";
        this.status = RequestStatus.PENDING;
        this.fromCity = "";
        this.toCity = "";
        this.departureAt = null;
        this.createdAt = null;
        this.decidedAt = null;
    }

    public RideRequestItem(String id, String rideId, String passengerId, String passengerName, String passengerFiliere, int seats, String message, String status, String fromCity, String toCity, @Nullable Timestamp departureAt, @Nullable Timestamp createdAt, @Nullable Timestamp decidedAt) {
        this.id = id;
        this.rideId = rideId;
        this.passengerId = passengerId;
        this.passengerName = passengerName;
        this.passengerFiliere = passengerFiliere;
        this.seats = seats;
        this.message = message;
        this.status = status;
        this.fromCity = fromCity;
        this.toCity = toCity;
        this.departureAt = departureAt;
        this.createdAt = createdAt;
        this.decidedAt = decidedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRideId() { return rideId; }
    public void setRideId(String rideId) { this.rideId = rideId; }
    public String getPassengerId() { return passengerId; }
    public void setPassengerId(String passengerId) { this.passengerId = passengerId; }
    public String getPassengerName() { return passengerName; }
    public void setPassengerName(String passengerName) { this.passengerName = passengerName; }
    public String getPassengerFiliere() { return passengerFiliere; }
    public void setPassengerFiliere(String passengerFiliere) { this.passengerFiliere = passengerFiliere; }
    public int getSeats() { return seats; }
    public void setSeats(int seats) { this.seats = seats; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getFromCity() { return fromCity; }
    public void setFromCity(String fromCity) { this.fromCity = fromCity; }
    public String getToCity() { return toCity; }
    public void setToCity(String toCity) { this.toCity = toCity; }
    @Nullable public Timestamp getDepartureAt() { return departureAt; }
    public void setDepartureAt(@Nullable Timestamp departureAt) { this.departureAt = departureAt; }
    @Nullable public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(@Nullable Timestamp createdAt) { this.createdAt = createdAt; }
    @Nullable public Timestamp getDecidedAt() { return decidedAt; }
    public void setDecidedAt(@Nullable Timestamp decidedAt) { this.decidedAt = decidedAt; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RideRequestItem that = (RideRequestItem) o;
        return Objects.equals(id, that.id) && Objects.equals(rideId, that.rideId) && Objects.equals(passengerId, that.passengerId) && Objects.equals(passengerName, that.passengerName) && Objects.equals(passengerFiliere, that.passengerFiliere) && Objects.equals(seats, that.seats) && Objects.equals(message, that.message) && Objects.equals(status, that.status) && Objects.equals(fromCity, that.fromCity) && Objects.equals(toCity, that.toCity) && Objects.equals(departureAt, that.departureAt) && Objects.equals(createdAt, that.createdAt) && Objects.equals(decidedAt, that.decidedAt);
    }

    @Override public int hashCode() { return Objects.hash(id, rideId, passengerId, passengerName, passengerFiliere, seats, message, status, fromCity, toCity, departureAt, createdAt, decidedAt); }

    @Override public String toString() {
        return "RideRequestItem(" + "id=" + id + ", " + "rideId=" + rideId + ", " + "passengerId=" + passengerId + ", " + "passengerName=" + passengerName + ", " + "passengerFiliere=" + passengerFiliere + ", " + "seats=" + seats + ", " + "message=" + message + ", " + "status=" + status + ", " + "fromCity=" + fromCity + ", " + "toCity=" + toCity + ", " + "departureAt=" + departureAt + ", " + "createdAt=" + createdAt + ", " + "decidedAt=" + decidedAt + ")";
    }
}
