package com.campusconnect.app.data;

import java.util.Objects;

/** Filtre d'affichage : un champ vide ne filtre pas. */
public final class ScheduleFilter {
    private final String filiere;
    private final int annee;
    private final String groupe;

    public ScheduleFilter() {
        this.filiere = "";
        this.annee = 0;
        this.groupe = "";
    }

    public ScheduleFilter(String filiere, int annee, String groupe) {
        this.filiere = filiere;
        this.annee = annee;
        this.groupe = groupe;
    }

    public ScheduleFilter(String filiere) {
        this(filiere, 0, "");
    }

    public ScheduleFilter(String filiere, int annee) {
        this(filiere, annee, "");
    }

    public String getFiliere() { return filiere; }
    public int getAnnee() { return annee; }
    public String getGroupe() { return groupe; }

    public boolean isEmpty() {
        return Texts.isBlank(filiere) && annee == 0 && Texts.isBlank(groupe);
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ScheduleFilter that = (ScheduleFilter) o;
        return Objects.equals(filiere, that.filiere) && Objects.equals(annee, that.annee) && Objects.equals(groupe, that.groupe);
    }

    @Override public int hashCode() { return Objects.hash(filiere, annee, groupe); }

    @Override public String toString() {
        return "ScheduleFilter(" + "filiere=" + filiere + ", " + "annee=" + annee + ", " + "groupe=" + groupe + ")";
    }
}
