package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.List;
import java.util.Objects;

public final class LocalAnswer {
    private final String text;
    private final List<String> sources;
    @Nullable private final Referral referral;

    public LocalAnswer(String text, List<String> sources, @Nullable Referral referral) {
        this.text = text;
        this.sources = sources;
        this.referral = referral;
    }

    public LocalAnswer(String text, List<String> sources) {
        this(text, sources, null);
    }

    public String getText() { return text; }
    public List<String> getSources() { return sources; }
    @Nullable public Referral getReferral() { return referral; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LocalAnswer that = (LocalAnswer) o;
        return Objects.equals(text, that.text) && Objects.equals(sources, that.sources) && Objects.equals(referral, that.referral);
    }

    @Override public int hashCode() { return Objects.hash(text, sources, referral); }

    @Override public String toString() {
        return "LocalAnswer(" + "text=" + text + ", " + "sources=" + sources + ", " + "referral=" + referral + ")";
    }
}
