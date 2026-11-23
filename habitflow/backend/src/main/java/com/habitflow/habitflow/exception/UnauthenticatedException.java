package com.habitflow.habitflow.exception;

public class UnauthenticatedException extends RuntimeException {

    public UnauthenticatedException() {
        super("You must be signed in to continue.");
    }
}
