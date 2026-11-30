package com.campusconnect.app.data;

public final class DeleteConfirm {
    private DeleteConfirm() {}

    public static String message(AdminSection section, String title) {
        String what;
        switch (section) {
            case ANNOUNCEMENTS: what = "l'annonce"; break;
            case EVENTS: what = "l'événement"; break;
            case COURSES: what = "le cours"; break;
            case EXAMS: what = "l'examen"; break;
            default: what = "cet élément";
        }
        return "Supprimer définitivement " + what + " « " + Texts.take(title, 60) + " » ? Cette action est enregistrée dans le journal et ne peut pas être annulée.";
    }
}
