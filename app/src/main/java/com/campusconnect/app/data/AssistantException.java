package com.campusconnect.app.data;

import androidx.annotation.Nullable;

public class AssistantException extends Exception {
    private final AssistantFailure failure;

    public AssistantException(AssistantFailure failure) {
        this(failure, null);
    }

    public AssistantException(AssistantFailure failure, @Nullable Throwable cause) {
        super(failure.getMessage(), cause);
        this.failure = failure;
    }

    public AssistantFailure getFailure() { return failure; }
}
