package com.habitflow.habitflow.exception;

public class CompletionNotFoundException extends RuntimeException {

    public CompletionNotFoundException() {
        super("No completion was found for that habit and date.");
    }
}
