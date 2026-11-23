package com.habitflow.habitflow.exception;

/** Thrown when a reminder does not exist or is not owned by the current user. */
public class ReminderNotFoundException extends RuntimeException {

    public ReminderNotFoundException() {
        super("Reminder not found.");
    }
}
