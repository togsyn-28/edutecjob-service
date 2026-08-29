package com.togsyn.tech.exception;

public class KeycloakProvisioningException extends RuntimeException {

    public KeycloakProvisioningException(String message, Throwable cause) {
        super(message, cause);
    }

    public KeycloakProvisioningException(String message) {
        super(message);
    }
}