package com.habitflow.habitflow.exception;

public class DuplicateCategoryNameException extends RuntimeException {

    public DuplicateCategoryNameException() {
        super("You already have a category with this name.");
    }
}
