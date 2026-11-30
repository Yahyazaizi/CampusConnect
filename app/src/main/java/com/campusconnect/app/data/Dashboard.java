package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Statistiques du tableau de bord : une valeur absente reste ABSENTE (jamais remplacée par 0). */
public final class Dashboard {
    @Nullable private final Long generatedAtMs;
    private final Map<String, Map<String, Long>> sections;
    private final Set<String> partial;
    private final Set<String> unavailable;

    public Dashboard(@Nullable Long generatedAtMs, Map<String, Map<String, Long>> sections, Set<String> partial, Set<String> unavailable) {
        this.generatedAtMs = generatedAtMs;
        this.sections = sections;
        this.partial = partial;
        this.unavailable = unavailable;
    }

    @Nullable public Long getGeneratedAtMs() { return generatedAtMs; }
    public Map<String, Map<String, Long>> getSections() { return sections; }
    public Set<String> getPartial() { return partial; }
    public Set<String> getUnavailable() { return unavailable; }

    @Nullable
    public Long value(String section, String key) {
        Map<String, Long> m = sections.get(section);
        return m == null ? null : m.get(key);
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Dashboard that = (Dashboard) o;
        return Objects.equals(generatedAtMs, that.generatedAtMs) && Objects.equals(sections, that.sections) && Objects.equals(partial, that.partial) && Objects.equals(unavailable, that.unavailable);
    }

    @Override public int hashCode() { return Objects.hash(generatedAtMs, sections, partial, unavailable); }

    @Override public String toString() {
        return "Dashboard(" + "generatedAtMs=" + generatedAtMs + ", " + "sections=" + sections + ", " + "partial=" + partial + ", " + "unavailable=" + unavailable + ")";
    }
}
