package com.gestattente.waitingroom.common.response;

import java.util.List;
import org.springframework.data.domain.Page;

public record PageResponse<T>(boolean success, List<T> data, PaginationMeta pagination) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(true, page.getContent(), PaginationMeta.from(page));
    }
}
