package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.List;
import java.util.Objects;

public final class UsersPage {
    private final List<AdminUser> users;
    @Nullable private final String next;

    public UsersPage(List<AdminUser> users, @Nullable String next) {
        this.users = users;
        this.next = next;
    }

    public List<AdminUser> getUsers() { return users; }
    @Nullable public String getNext() { return next; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UsersPage that = (UsersPage) o;
        return Objects.equals(users, that.users) && Objects.equals(next, that.next);
    }

    @Override public int hashCode() { return Objects.hash(users, next); }

    @Override public String toString() {
        return "UsersPage(" + "users=" + users + ", " + "next=" + next + ")";
    }
}
