package com.campusconnect.app.data;

import java.util.Objects;

/** Triplet immuable (remplace kotlin.Triple dans le code Java). */
public final class Tuple3<A, B, C> {
    private final A first;
    private final B second;
    private final C third;

    public Tuple3(A first, B second, C third) {
        this.first = first;
        this.second = second;
        this.third = third;
    }

    public A getFirst() { return first; }

    public B getSecond() { return second; }

    public C getThird() { return third; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Tuple3<?, ?, ?> that = (Tuple3<?, ?, ?>) o;
        return Objects.equals(first, that.first) && Objects.equals(second, that.second) && Objects.equals(third, that.third);
    }

    @Override public int hashCode() { return Objects.hash(first, second, third); }

    @Override public String toString() { return "(" + first + ", " + second + ", " + third + ")"; }
}
