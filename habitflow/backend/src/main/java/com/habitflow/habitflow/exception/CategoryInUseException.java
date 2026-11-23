package com.habitflow.habitflow.exception;

public class CategoryInUseException extends RuntimeException {

    private final int habitCount;

    public CategoryInUseException(int habitCount) {
        super("This category is used by " + habitCount + " habit(s). Reassign them before deleting it.");
        this.habitCount = habitCount;
    }

    public int getHabitCount() {
        return habitCount;
    }
}
