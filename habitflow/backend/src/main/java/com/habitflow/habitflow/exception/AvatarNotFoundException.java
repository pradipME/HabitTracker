package com.habitflow.habitflow.exception;

public class AvatarNotFoundException extends RuntimeException {

    public AvatarNotFoundException() {
        super("No profile picture has been uploaded.");
    }
}
