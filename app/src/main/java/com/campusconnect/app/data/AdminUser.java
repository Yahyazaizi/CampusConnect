package com.campusconnect.app.data;

import java.util.Objects;

public final class AdminUser {
    private final String uid;
    private final String name;
    private final String email;
    private final Role role;
    private final String filiere;

    public AdminUser(String uid, String name, String email, Role role, String filiere) {
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.role = role;
        this.filiere = filiere;
    }

    public String getUid() { return uid; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public Role getRole() { return role; }
    public String getFiliere() { return filiere; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AdminUser that = (AdminUser) o;
        return Objects.equals(uid, that.uid) && Objects.equals(name, that.name) && Objects.equals(email, that.email) && Objects.equals(role, that.role) && Objects.equals(filiere, that.filiere);
    }

    @Override public int hashCode() { return Objects.hash(uid, name, email, role, filiere); }

    @Override public String toString() {
        return "AdminUser(" + "uid=" + uid + ", " + "name=" + name + ", " + "email=" + email + ", " + "role=" + role + ", " + "filiere=" + filiere + ")";
    }
}
