package com.habitflow.habitflow.exception;

public class DuplicateCompletionException extends RuntimeException {

    public DuplicateCompletionException() {
        super("This habit is already completed for that date.");
    }
}
