package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class AssistantMessage {
    private final AssistantRole role;
    private final String text;
    private final long atMillis;
    @Nullable private final ReplyStatus status;
    private final List<String> sources;
    @Nullable private final Referral referral;

    public AssistantMessage(AssistantRole role, String text, long atMillis, @Nullable ReplyStatus status, List<String> sources, @Nullable Referral referral) {
        this.role = role;
        this.text = text;
        this.atMillis = atMillis;
        this.status = status;
        this.sources = sources;
        this.referral = referral;
    }

    public AssistantMessage(AssistantRole role, String text) {
        this(role, text, 0L, null, Collections.emptyList(), null);
    }

    public AssistantMessage(AssistantRole role, String text, long atMillis) {
        this(role, text, atMillis, null, Collections.emptyList(), null);
    }

    public AssistantMessage(AssistantRole role, String text, long atMillis, @Nullable ReplyStatus status) {
        this(role, text, atMillis, status, Collections.emptyList(), null);
    }

    public AssistantMessage(AssistantRole role, String text, long atMillis, @Nullable ReplyStatus status, List<String> sources) {
        this(role, text, atMillis, status, sources, null);
    }

    public AssistantRole getRole() { return role; }
    public String getText() { return text; }
    public long getAtMillis() { return atMillis; }
    @Nullable public ReplyStatus getStatus() { return status; }
    public List<String> getSources() { return sources; }
    @Nullable public Referral getReferral() { return referral; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AssistantMessage that = (AssistantMessage) o;
        return Objects.equals(role, that.role) && Objects.equals(text, that.text) && Objects.equals(atMillis, that.atMillis) && Objects.equals(status, that.status) && Objects.equals(sources, that.sources) && Objects.equals(referral, that.referral);
    }

    @Override public int hashCode() { return Objects.hash(role, text, atMillis, status, sources, referral); }

    @Override public String toString() {
        return "AssistantMessage(" + "role=" + role + ", " + "text=" + text + ", " + "atMillis=" + atMillis + ", " + "status=" + status + ", " + "sources=" + sources + ", " + "referral=" + referral + ")";
    }
}
