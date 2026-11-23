package com.habitflow.habitflow.exception;

public class InvalidTokenException extends RuntimeException {

    public InvalidTokenException() {
        super("Invalid or expired authentication token.");
    }
}
