package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Objects;

public final class ApiError {
    private final ApiErrorKind kind;
    private final String message;
    private final boolean retryable;
    @Nullable private final Integer httpCode;

    public ApiError(ApiErrorKind kind, String message, boolean retryable, @Nullable Integer httpCode) {
        this.kind = kind;
        this.message = message;
        this.retryable = retryable;
        this.httpCode = httpCode;
    }

    public ApiError(ApiErrorKind kind, String message, boolean retryable) {
        this(kind, message, retryable, null);
    }

    public ApiErrorKind getKind() { return kind; }
    public String getMessage() { return message; }
    public boolean getRetryable() { return retryable; }
    @Nullable public Integer getHttpCode() { return httpCode; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ApiError that = (ApiError) o;
        return Objects.equals(kind, that.kind) && Objects.equals(message, that.message) && Objects.equals(retryable, that.retryable) && Objects.equals(httpCode, that.httpCode);
    }

    @Override public int hashCode() { return Objects.hash(kind, message, retryable, httpCode); }

    @Override public String toString() {
        return "ApiError(" + "kind=" + kind + ", " + "message=" + message + ", " + "retryable=" + retryable + ", " + "httpCode=" + httpCode + ")";
    }
}
