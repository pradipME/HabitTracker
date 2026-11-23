package com.habitflow.habitflow.dto;

import com.habitflow.habitflow.entity.CustomCategory;
import com.habitflow.habitflow.util.DefaultCategories.DefaultCategory;

import java.time.LocalDateTime;

/** Unified shape for built-in and user-defined categories. */
public record CategoryResponse(
        String id,
        String name,
        String icon,
        String color,
        boolean custom,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static CategoryResponse fromDefault(DefaultCategory category) {
        return new CategoryResponse(
                category.value(), category.label(), category.icon(), category.color(),
                false, null, null
        );
    }

    public static CategoryResponse from(CustomCategory category) {
        return new CategoryResponse(
                category.getId().toString(),
                category.getName(),
                category.getIcon(),
                category.getColor(),
                true,
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }
}
