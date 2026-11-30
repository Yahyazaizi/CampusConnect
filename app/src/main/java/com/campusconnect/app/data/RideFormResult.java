package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Map;
import java.util.Objects;

public final class RideFormResult {
    private final Map<String, String> errors;
    @Nullable private final RideDraft draft;

    public RideFormResult(Map<String, String> errors, @Nullable RideDraft draft) {
        this.errors = errors;
        this.draft = draft;
    }

    public Map<String, String> getErrors() { return errors; }
    @Nullable public RideDraft getDraft() { return draft; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RideFormResult that = (RideFormResult) o;
        return Objects.equals(errors, that.errors) && Objects.equals(draft, that.draft);
    }

    @Override public int hashCode() { return Objects.hash(errors, draft); }

    @Override public String toString() {
        return "RideFormResult(" + "errors=" + errors + ", " + "draft=" + draft + ")";
    }
}
