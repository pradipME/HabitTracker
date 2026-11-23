package com.habitflow.habitflow.exception;

public class HabitNotScheduledException extends RuntimeException {

    public HabitNotScheduledException() {
        super("This habit is not scheduled for that date.");
    }
}
