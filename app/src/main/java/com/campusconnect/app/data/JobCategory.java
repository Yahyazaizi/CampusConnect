package com.campusconnect.app.data;

public enum JobCategory {
    ALL("Toutes"),
    INFORMATIQUE("Informatique & Dev"),
    IA_DATA("IA & Big Data"),
    RESEAUX("Réseaux & Cyber"),
    GENIE_CIVIL("Génie Civil"),
    FINANCE("Finance & Gestion");

    private final String label;

    JobCategory(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
