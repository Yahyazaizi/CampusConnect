package com.campusconnect.app.data;

public enum ContractType {
    STAGE_PFE("Stage PFE"),
    STAGE_TECHNIQUE("Stage Technique"),
    CDI("CDI"),
    CDD("CDD"),
    FREELANCE("Freelance");

    private final String label;

    ContractType(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
