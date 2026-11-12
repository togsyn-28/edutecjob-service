package com.togsyn.tech.exception;

public class AttemptExpiredException extends RuntimeException {

    public AttemptExpiredException(String message) {
        super(message);
    }

}
