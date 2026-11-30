package com.campusconnect.app.data;

import java.util.Objects;

public final class AssistantFailure {
    private final AssistantErrorKind kind;
    private final String message;
    private final int retryAfterSec;

    public AssistantFailure(AssistantErrorKind kind, String message, int retryAfterSec) {
        this.kind = kind;
        this.message = message;
        this.retryAfterSec = retryAfterSec;
    }

    public AssistantFailure(AssistantErrorKind kind, String message) {
        this(kind, message, 0);
    }

    public AssistantErrorKind getKind() { return kind; }
    public String getMessage() { return message; }
    public int getRetryAfterSec() { return retryAfterSec; }

    /** Vrai si un nouvel essai a un sens (pas pour une limite quotidienne, une configuration ou une session absente). */
    public boolean getRetryable() {
        return kind == AssistantErrorKind.NETWORK || kind == AssistantErrorKind.SERVICE_DOWN
                || kind == AssistantErrorKind.RATE_LIMIT || kind == AssistantErrorKind.UNKNOWN;
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AssistantFailure that = (AssistantFailure) o;
        return Objects.equals(kind, that.kind) && Objects.equals(message, that.message) && Objects.equals(retryAfterSec, that.retryAfterSec);
    }

    @Override public int hashCode() { return Objects.hash(kind, message, retryAfterSec); }

    @Override public String toString() {
        return "AssistantFailure(" + "kind=" + kind + ", " + "message=" + message + ", " + "retryAfterSec=" + retryAfterSec + ")";
    }
}
