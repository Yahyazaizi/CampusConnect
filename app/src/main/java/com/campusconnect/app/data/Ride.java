package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Trajet de covoiturage (collection rides) : document public écrit par le serveur. */
public final class Ride {
    @DocumentId private String id;
    private String driverId;
    private String driverName;
    private String driverFiliere;
    private String fromCity;
    private String toCity;
    private Timestamp departureAt;
    private int seats;
    private int seatsLeft;
    private int pendingCount;
    private int contribution;
    private String description;
    private String status;
    @Nullable private Timestamp createdAt;
    @Nullable private Timestamp updatedAt;

    public Ride() {
        this.id = "";
        this.driverId = "";
        this.driverName = "";
        this.driverFiliere = "";
        this.fromCity = "";
        this.toCity = "";
        this.departureAt = Timestamp.now();
        this.seats = 1;
        this.seatsLeft = 0;
        this.pendingCount = 0;
        this.contribution = 0;
        this.description = "";
        this.status = RideStatus.OPEN;
        this.createdAt = null;
        this.updatedAt = null;
    }

    public Ride(String id, String driverId, String driverName, String driverFiliere, String fromCity, String toCity, Timestamp departureAt, int seats, int seatsLeft, int pendingCount, int contribution, String description, String status, @Nullable Timestamp createdAt, @Nullable Timestamp updatedAt) {
        this.id = id;
        this.driverId = driverId;
        this.driverName = driverName;
        this.driverFiliere = driverFiliere;
        this.fromCity = fromCity;
        this.toCity = toCity;
        this.departureAt = departureAt;
        this.seats = seats;
        this.seatsLeft = seatsLeft;
        this.pendingCount = pendingCount;
        this.contribution = contribution;
        this.description = description;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getDriverId() { return driverId; }
    public void setDriverId(String driverId) { this.driverId = driverId; }
    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }
    public String getDriverFiliere() { return driverFiliere; }
    public void setDriverFiliere(String driverFiliere) { this.driverFiliere = driverFiliere; }
    public String getFromCity() { return fromCity; }
    public void setFromCity(String fromCity) { this.fromCity = fromCity; }
    public String getToCity() { return toCity; }
    public void setToCity(String toCity) { this.toCity = toCity; }
    public Timestamp getDepartureAt() { return departureAt; }
    public void setDepartureAt(Timestamp departureAt) { this.departureAt = departureAt; }
    public int getSeats() { return seats; }
    public void setSeats(int seats) { this.seats = seats; }
    public int getSeatsLeft() { return seatsLeft; }
    public void setSeatsLeft(int seatsLeft) { this.seatsLeft = seatsLeft; }
    public int getPendingCount() { return pendingCount; }
    public void setPendingCount(int pendingCount) { this.pendingCount = pendingCount; }
    public int getContribution() { return contribution; }
    public void setContribution(int contribution) { this.contribution = contribution; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    @Nullable public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(@Nullable Timestamp createdAt) { this.createdAt = createdAt; }
    @Nullable public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(@Nullable Timestamp updatedAt) { this.updatedAt = updatedAt; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Ride that = (Ride) o;
        return Objects.equals(id, that.id) && Objects.equals(driverId, that.driverId) && Objects.equals(driverName, that.driverName) && Objects.equals(driverFiliere, that.driverFiliere) && Objects.equals(fromCity, that.fromCity) && Objects.equals(toCity, that.toCity) && Objects.equals(departureAt, that.departureAt) && Objects.equals(seats, that.seats) && Objects.equals(seatsLeft, that.seatsLeft) && Objects.equals(pendingCount, that.pendingCount) && Objects.equals(contribution, that.contribution) && Objects.equals(description, that.description) && Objects.equals(status, that.status) && Objects.equals(createdAt, that.createdAt) && Objects.equals(updatedAt, that.updatedAt);
    }

    @Override public int hashCode() { return Objects.hash(id, driverId, driverName, driverFiliere, fromCity, toCity, departureAt, seats, seatsLeft, pendingCount, contribution, description, status, createdAt, updatedAt); }

    @Override public String toString() {
        return "Ride(" + "id=" + id + ", " + "driverId=" + driverId + ", " + "driverName=" + driverName + ", " + "driverFiliere=" + driverFiliere + ", " + "fromCity=" + fromCity + ", " + "toCity=" + toCity + ", " + "departureAt=" + departureAt + ", " + "seats=" + seats + ", " + "seatsLeft=" + seatsLeft + ", " + "pendingCount=" + pendingCount + ", " + "contribution=" + contribution + ", " + "description=" + description + ", " + "status=" + status + ", " + "createdAt=" + createdAt + ", " + "updatedAt=" + updatedAt + ")";
    }
}
