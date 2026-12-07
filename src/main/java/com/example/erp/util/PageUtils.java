package com.example.erp.util;

import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Cuts one page out of an already filtered and sorted list.
 * Filtering happens in memory (see the list methods in the services), so the paging has to happen after it.
 */
public final class PageUtils {

    private PageUtils() {
    }

    public static <T> List<T> pageContent(List<T> items, Pageable pageable) {
        int start = (int) Math.min(pageable.getOffset(), items.size());
        int end = Math.min(start + pageable.getPageSize(), items.size());
        return items.subList(start, end);
    }
}
