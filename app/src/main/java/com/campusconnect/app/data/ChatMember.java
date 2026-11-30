package com.campusconnect.app.data;

import java.util.Objects;

/** Participant tel qu'il apparaît dans une conversation. */
public final class ChatMember {
    private String name;
    private String photoUrl;

    public ChatMember() {
        this.name = "";
        this.photoUrl = "";
    }

    public ChatMember(String name, String photoUrl) {
        this.name = name;
        this.photoUrl = photoUrl;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ChatMember that = (ChatMember) o;
        return Objects.equals(name, that.name) && Objects.equals(photoUrl, that.photoUrl);
    }

    @Override public int hashCode() { return Objects.hash(name, photoUrl); }

    @Override public String toString() {
        return "ChatMember(" + "name=" + name + ", " + "photoUrl=" + photoUrl + ")";
    }
}
