package com.habitflow.habitflow.util;

import java.util.Set;

/** Shared validation rules for the icon and color pickers used by the habit form. */
public final class HabitOptions {

    public static final String ICON_PATTERN =
            "^(heart|dumbbell|book|zap|brain|user|sparkles|target|sun|moon|droplet|coffee)$";
    public static final String COLOR_PATTERN = "^#[0-9A-Fa-f]{6}$";

    public static final Set<String> ICONS = Set.of(
            "heart", "dumbbell", "book", "zap", "brain", "user",
            "sparkles", "target", "sun", "moon", "droplet", "coffee"
    );

    private HabitOptions() {
    }
}
