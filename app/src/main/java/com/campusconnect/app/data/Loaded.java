package com.campusconnect.app.data;

import java.util.List;
import java.util.Objects;

/** Résultat d'un chargement : {@code skipped} documents illisibles (types incorrects…) ont été ignorés. */
public final class Loaded<T> {
    private final List<T> items;
    private final int skipped;

    public Loaded(List<T> items, int skipped) {
        this.items = items;
        this.skipped = skipped;
    }

    public List<T> getItems() { return items; }

    public int getSkipped() { return skipped; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Loaded<?> that = (Loaded<?>) o;
        return skipped == that.skipped && Objects.equals(items, that.items);
    }

    @Override public int hashCode() { return Objects.hash(items, skipped); }

    @Override public String toString() { return "Loaded(items=" + items + ", skipped=" + skipped + ")"; }
}
