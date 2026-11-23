package com.habitflow.habitflow.exception;

public class GoalNotFoundException extends RuntimeException {

    public GoalNotFoundException() {
        super("Goal not found.");
    }
}
