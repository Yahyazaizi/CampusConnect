package com.campusconnect.app.data;

import java.util.Map;
import java.util.Objects;

public final class AuditEntry {
    private final String id;
    private final long atMs;
    private final String actorUid;
    private final String action;
    private final String targetType;
    private final String targetId;
    private final Map<String, Object> details;

    public AuditEntry(String id, long atMs, String actorUid, String action, String targetType, String targetId, Map<String, Object> details) {
        this.id = id;
        this.atMs = atMs;
        this.actorUid = actorUid;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.details = details;
    }

    public String getId() { return id; }
    public long getAtMs() { return atMs; }
    public String getActorUid() { return actorUid; }
    public String getAction() { return action; }
    public String getTargetType() { return targetType; }
    public String getTargetId() { return targetId; }
    public Map<String, Object> getDetails() { return details; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AuditEntry that = (AuditEntry) o;
        return Objects.equals(id, that.id) && Objects.equals(atMs, that.atMs) && Objects.equals(actorUid, that.actorUid) && Objects.equals(action, that.action) && Objects.equals(targetType, that.targetType) && Objects.equals(targetId, that.targetId) && Objects.equals(details, that.details);
    }

    @Override public int hashCode() { return Objects.hash(id, atMs, actorUid, action, targetType, targetId, details); }

    @Override public String toString() {
        return "AuditEntry(" + "id=" + id + ", " + "atMs=" + atMs + ", " + "actorUid=" + actorUid + ", " + "action=" + action + ", " + "targetType=" + targetType + ", " + "targetId=" + targetId + ", " + "details=" + details + ")";
    }
}
