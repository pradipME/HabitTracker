package com.habitflow.habitflow.exception;

public class FutureDateException extends RuntimeException {

    public FutureDateException() {
        super("Future dates cannot be tracked.");
    }
}
