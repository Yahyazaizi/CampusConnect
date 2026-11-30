package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Objects;

/** Service administratif vers lequel orienter l'étudiant. Les champs absents sont null : aucun contact n'est inventé. */
public final class Referral {
    private final String name;
    @Nullable private final String email;
    @Nullable private final String phone;
    @Nullable private final String hours;
    @Nullable private final String location;

    public Referral(String name, @Nullable String email, @Nullable String phone, @Nullable String hours, @Nullable String location) {
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.hours = hours;
        this.location = location;
    }

    public Referral(String name) {
        this(name, null, null, null, null);
    }

    public Referral(String name, @Nullable String email) {
        this(name, email, null, null, null);
    }

    public Referral(String name, @Nullable String email, @Nullable String phone) {
        this(name, email, phone, null, null);
    }

    public Referral(String name, @Nullable String email, @Nullable String phone, @Nullable String hours) {
        this(name, email, phone, hours, null);
    }

    public String getName() { return name; }
    @Nullable public String getEmail() { return email; }
    @Nullable public String getPhone() { return phone; }
    @Nullable public String getHours() { return hours; }
    @Nullable public String getLocation() { return location; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Referral that = (Referral) o;
        return Objects.equals(name, that.name) && Objects.equals(email, that.email) && Objects.equals(phone, that.phone) && Objects.equals(hours, that.hours) && Objects.equals(location, that.location);
    }

    @Override public int hashCode() { return Objects.hash(name, email, phone, hours, location); }

    @Override public String toString() {
        return "Referral(" + "name=" + name + ", " + "email=" + email + ", " + "phone=" + phone + ", " + "hours=" + hours + ", " + "location=" + location + ")";
    }
}
