package com.togsyn.tech.exception;

public class NotificationNotFoundException
        extends RuntimeException {

    public NotificationNotFoundException(
            String message) {

        super(message);
    }
}