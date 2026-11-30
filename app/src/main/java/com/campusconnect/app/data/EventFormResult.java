package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Map;
import java.util.Objects;

public final class EventFormResult {
    private final Map<String, String> errors;
    @Nullable private final EventDraft draft;

    public EventFormResult(Map<String, String> errors, @Nullable EventDraft draft) {
        this.errors = errors;
        this.draft = draft;
    }

    public Map<String, String> getErrors() { return errors; }
    @Nullable public EventDraft getDraft() { return draft; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EventFormResult that = (EventFormResult) o;
        return Objects.equals(errors, that.errors) && Objects.equals(draft, that.draft);
    }

    @Override public int hashCode() { return Objects.hash(errors, draft); }

    @Override public String toString() {
        return "EventFormResult(" + "errors=" + errors + ", " + "draft=" + draft + ")";
    }
}
