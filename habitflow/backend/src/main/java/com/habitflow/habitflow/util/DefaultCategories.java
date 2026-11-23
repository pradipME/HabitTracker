package com.habitflow.habitflow.util;

import com.habitflow.habitflow.entity.HabitCategory;

import java.util.List;
import java.util.Locale;

/** Immutable built-in categories. Their values match the Phase 5 enum so existing habits stay valid. */
public final class DefaultCategories {

    public record DefaultCategory(String value, String label, String icon, String color) {
    }

    public static final List<DefaultCategory> ALL = List.of(
            new DefaultCategory(HabitCategory.HEALTH.name(), "Health", "heart", "#DC3545"),
            new DefaultCategory(HabitCategory.FITNESS.name(), "Fitness", "dumbbell", "#D97706"),
            new DefaultCategory(HabitCategory.LEARNING.name(), "Learning", "book", "#0EA5E9"),
            new DefaultCategory(HabitCategory.PRODUCTIVITY.name(), "Productivity", "zap", "#6C5CE7"),
            new DefaultCategory(HabitCategory.MINDFULNESS.name(), "Mindfulness", "brain", "#2D9D78"),
            new DefaultCategory(HabitCategory.PERSONAL.name(), "Personal", "user", "#EC4899"),
            new DefaultCategory(HabitCategory.OTHER.name(), "Other", "sparkles", "#F59E0B")
    );

    private DefaultCategories() {
    }

    public static DefaultCategory findByValue(String value) {
        if (value == null) {
            return null;
        }
        return ALL.stream()
                .filter(category -> category.value().equalsIgnoreCase(value.trim()))
                .findFirst()
                .orElse(null);
    }

    /** Blocks ambiguous custom names that collide with a built-in label or value. */
    public static boolean isReservedName(String name) {
        if (name == null) {
            return false;
        }
        String candidate = name.trim().toLowerCase(Locale.ROOT);
        return ALL.stream().anyMatch(category ->
                category.label().toLowerCase(Locale.ROOT).equals(candidate)
                        || category.value().toLowerCase(Locale.ROOT).equals(candidate));
    }
}
