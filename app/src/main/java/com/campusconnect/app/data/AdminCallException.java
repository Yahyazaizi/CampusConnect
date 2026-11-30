package com.campusconnect.app.data;

import androidx.annotation.Nullable;

public class AdminCallException extends Exception {
    private final String code;

    public AdminCallException(@Nullable String code, String message) {
        super(message);
        this.code = code;
    }

    @Nullable
    public String getCode() { return code; }
}
