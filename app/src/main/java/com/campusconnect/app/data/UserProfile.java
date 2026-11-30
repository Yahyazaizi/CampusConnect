package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Profil étudiant (collection users/{uid}). Ne pas ajouter de propriété calculée : Firestore la sérialiserait comme un champ. */
public final class UserProfile {
    private String uid;
    private String name;
    private String nom;
    private String prenom;
    private String email;
    private String filiere;
    private int anneeEtude;
    private String groupe;
    private String photoUrl;
    private String role;
    @Nullable private Timestamp createdAt;
    private String fcmToken;

    public UserProfile() {
        this.uid = "";
        this.name = "";
        this.nom = "";
        this.prenom = "";
        this.email = "";
        this.filiere = "";
        this.anneeEtude = 0;
        this.groupe = "";
        this.photoUrl = "";
        this.role = Role.ETUDIANT.name();
        this.createdAt = null;
        this.fcmToken = "";
    }

    public UserProfile(String uid, String name, String nom, String prenom, String email, String filiere, int anneeEtude, String groupe, String photoUrl, String role, @Nullable Timestamp createdAt, String fcmToken) {
        this.uid = uid;
        this.name = name;
        this.nom = nom;
        this.prenom = prenom;
        this.email = email;
        this.filiere = filiere;
        this.anneeEtude = anneeEtude;
        this.groupe = groupe;
        this.photoUrl = photoUrl;
        this.role = role;
        this.createdAt = createdAt;
        this.fcmToken = fcmToken;
    }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getFiliere() { return filiere; }
    public void setFiliere(String filiere) { this.filiere = filiere; }
    public int getAnneeEtude() { return anneeEtude; }
    public void setAnneeEtude(int anneeEtude) { this.anneeEtude = anneeEtude; }
    public String getGroupe() { return groupe; }
    public void setGroupe(String groupe) { this.groupe = groupe; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    @Nullable public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(@Nullable Timestamp createdAt) { this.createdAt = createdAt; }
    public String getFcmToken() { return fcmToken; }
    public void setFcmToken(String fcmToken) { this.fcmToken = fcmToken; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UserProfile that = (UserProfile) o;
        return Objects.equals(uid, that.uid) && Objects.equals(name, that.name) && Objects.equals(nom, that.nom) && Objects.equals(prenom, that.prenom) && Objects.equals(email, that.email) && Objects.equals(filiere, that.filiere) && Objects.equals(anneeEtude, that.anneeEtude) && Objects.equals(groupe, that.groupe) && Objects.equals(photoUrl, that.photoUrl) && Objects.equals(role, that.role) && Objects.equals(createdAt, that.createdAt) && Objects.equals(fcmToken, that.fcmToken);
    }

    @Override public int hashCode() { return Objects.hash(uid, name, nom, prenom, email, filiere, anneeEtude, groupe, photoUrl, role, createdAt, fcmToken); }

    @Override public String toString() {
        return "UserProfile(" + "uid=" + uid + ", " + "name=" + name + ", " + "nom=" + nom + ", " + "prenom=" + prenom + ", " + "email=" + email + ", " + "filiere=" + filiere + ", " + "anneeEtude=" + anneeEtude + ", " + "groupe=" + groupe + ", " + "photoUrl=" + photoUrl + ", " + "role=" + role + ", " + "createdAt=" + createdAt + ", " + "fcmToken=" + fcmToken + ")";
    }
}
