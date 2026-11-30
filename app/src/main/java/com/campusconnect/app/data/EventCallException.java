package com.campusconnect.app.data;

import androidx.annotation.Nullable;

/** Refus ou échec d'une Cloud Function. {@code code} = nom du code Firebase (ALREADY_EXISTS, PERMISSION_DENIED…). */
public class EventCallException extends Exception {
    @Nullable private final String code;

    public EventCallException(@Nullable String code, String message) {
        super(message);
        this.code = code;
    }

    @Nullable
    public String getCode() {
        return code;
    }
}
