package com.campusconnect.app.data;

import java.util.List;
import java.util.Objects;

public final class PageResult<T> {
    private final List<T> items;
    private final int page;
    private final int pageCount;
    private final int total;

    public PageResult(List<T> items, int page, int pageCount, int total) {
        this.items = items;
        this.page = page;
        this.pageCount = pageCount;
        this.total = total;
    }

    public List<T> getItems() { return items; }
    public int getPage() { return page; }
    public int getPageCount() { return pageCount; }
    public int getTotal() { return total; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PageResult<?> that = (PageResult<?>) o;
        return Objects.equals(items, that.items) && Objects.equals(page, that.page) && Objects.equals(pageCount, that.pageCount) && Objects.equals(total, that.total);
    }

    @Override public int hashCode() { return Objects.hash(items, page, pageCount, total); }

    @Override public String toString() {
        return "PageResult(" + "items=" + items + ", " + "page=" + page + ", " + "pageCount=" + pageCount + ", " + "total=" + total + ")";
    }
}
