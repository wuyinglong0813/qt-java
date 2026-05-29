package com.quantumtrade.infra.response;

import java.util.Collections;
import java.util.List;

/**
 * 分页结果。配合 {@link ApiResponse} 用作 data 字段。
 */
public final class PageResult<T> {

    private final long total;
    private final int page;
    private final int size;
    private final List<T> items;

    private PageResult(long total, int page, int size, List<T> items) {
        if (page < 1) {
            throw new IllegalArgumentException("page 必须 >= 1");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size 必须 >= 1");
        }
        this.total = total;
        this.page = page;
        this.size = size;
        this.items = items == null ? Collections.emptyList() : Collections.unmodifiableList(items);
    }

    public static <T> PageResult<T> of(long total, int page, int size, List<T> items) {
        return new PageResult<>(total, page, size, items);
    }

    public static <T> PageResult<T> empty(int page, int size) {
        return new PageResult<>(0, page, size, Collections.emptyList());
    }

    public long getTotal() { return total; }
    public int getPage() { return page; }
    public int getSize() { return size; }
    public List<T> getItems() { return items; }
}
