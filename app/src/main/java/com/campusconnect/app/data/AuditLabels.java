package com.campusconnect.app.data;

import java.util.Map;

public final class AuditLabels {
    private AuditLabels() {}

    public static String describe(String action) {
        switch (action) {
            case "ROLE_CHANGED": return "Rôle modifié";
            case "CONTENT_CREATED": return "Contenu créé";
            case "CONTENT_UPDATED": return "Contenu modifié";
            case "CONTENT_DELETED": return "Contenu supprimé";
            case "RIDE_REQUESTS_VIEWED": return "Demandes de covoiturage consultées";
            default: return "Action : " + action;
        }
    }

    public static String detail(Map<String, Object> details) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Object> e : details.entrySet()) {
            Object v = e.getValue();
            if (v instanceof String || v instanceof Number || v instanceof Boolean) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(e.getKey()).append(" : ").append(v);
            }
        }
        return sb.toString();
    }
}
