package com.habitflow.habitflow.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** Consistent paginated response for the habit list endpoint. */
public record HabitPageResponse(
        List<HabitResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
    public static HabitPageResponse from(Page<HabitResponse> page) {
        return new HabitPageResponse(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }
}
