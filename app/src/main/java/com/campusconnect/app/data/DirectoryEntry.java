package com.campusconnect.app.data;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Annuaire minimal : directory/{uid}. */
public final class DirectoryEntry {
    @DocumentId private String uid;
    private String name;
    private String nameLower;
    private String filiere;
    private int anneeEtude;
    private String photoUrl;

    public DirectoryEntry() {
        this.uid = "";
        this.name = "";
        this.nameLower = "";
        this.filiere = "";
        this.anneeEtude = 0;
        this.photoUrl = "";
    }

    public DirectoryEntry(String uid, String name, String nameLower, String filiere, int anneeEtude, String photoUrl) {
        this.uid = uid;
        this.name = name;
        this.nameLower = nameLower;
        this.filiere = filiere;
        this.anneeEtude = anneeEtude;
        this.photoUrl = photoUrl;
    }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNameLower() { return nameLower; }
    public void setNameLower(String nameLower) { this.nameLower = nameLower; }
    public String getFiliere() { return filiere; }
    public void setFiliere(String filiere) { this.filiere = filiere; }
    public int getAnneeEtude() { return anneeEtude; }
    public void setAnneeEtude(int anneeEtude) { this.anneeEtude = anneeEtude; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DirectoryEntry that = (DirectoryEntry) o;
        return Objects.equals(uid, that.uid) && Objects.equals(name, that.name) && Objects.equals(nameLower, that.nameLower) && Objects.equals(filiere, that.filiere) && Objects.equals(anneeEtude, that.anneeEtude) && Objects.equals(photoUrl, that.photoUrl);
    }

    @Override public int hashCode() { return Objects.hash(uid, name, nameLower, filiere, anneeEtude, photoUrl); }

    @Override public String toString() {
        return "DirectoryEntry(" + "uid=" + uid + ", " + "name=" + name + ", " + "nameLower=" + nameLower + ", " + "filiere=" + filiere + ", " + "anneeEtude=" + anneeEtude + ", " + "photoUrl=" + photoUrl + ")";
    }
}
