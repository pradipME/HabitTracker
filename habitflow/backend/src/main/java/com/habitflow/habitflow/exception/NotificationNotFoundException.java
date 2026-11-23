package com.habitflow.habitflow.exception;

/** Thrown when a notification does not exist or is not owned by the current user. */
public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException() {
        super("Notification not found.");
    }
}
