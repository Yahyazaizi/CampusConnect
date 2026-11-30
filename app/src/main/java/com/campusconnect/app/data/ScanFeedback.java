package com.campusconnect.app.data;

import java.util.Objects;

public final class ScanFeedback {
    private final ScanKind kind;
    private final String title;
    private final String detail;

    public ScanFeedback(ScanKind kind, String title, String detail) {
        this.kind = kind;
        this.title = title;
        this.detail = detail;
    }

    public ScanKind getKind() { return kind; }
    public String getTitle() { return title; }
    public String getDetail() { return detail; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ScanFeedback that = (ScanFeedback) o;
        return Objects.equals(kind, that.kind) && Objects.equals(title, that.title) && Objects.equals(detail, that.detail);
    }

    @Override public int hashCode() { return Objects.hash(kind, title, detail); }

    @Override public String toString() {
        return "ScanFeedback(" + "kind=" + kind + ", " + "title=" + title + ", " + "detail=" + detail + ")";
    }
}
