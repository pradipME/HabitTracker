package com.habitflow.habitflow.exception;

public class DuplicateHabitNameException extends RuntimeException {

    public DuplicateHabitNameException() {
        super("You already have a habit with this name.");
    }
}
