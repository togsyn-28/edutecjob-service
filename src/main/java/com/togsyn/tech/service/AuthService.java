package com.togsyn.tech.service;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.UserDetailsRepository;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    private final KeycloakService keycloakService;
    private final UserDetailsRepository userDetailsRepository;

    public AuthService(KeycloakService keycloakService, UserDetailsRepository userDetailsRepository) {
        this.keycloakService = keycloakService;
        this.userDetailsRepository = userDetailsRepository;
    }

    /**
     * Deliberately does NOT reveal whether the email is registered.
     * Previously this threw UserNotFoundException for unregistered emails,
     * which the frontend (or a network inspector) could use to enumerate
     * valid accounts — the response for "no such user" was distinguishable
     * from "reset email sent". Now both paths behave identically to the
     * caller; only the server log records which case actually happened.
     */
    public void sendResetPasswordEmail(String email) {
        logger.info("Forgot password request received for email: {}", email);

        UserDetails user = userDetailsRepository.findByEmail(email);

        if (user == null) {
            logger.warn("Forgot password requested for unregistered email: {} — " +
                    "returning generic success to avoid user enumeration", email);
            return; // silently no-op — caller sees the same "success" response either way
        }

        try {
            keycloakService.sendPasswordResetEmail(email);
            logger.info("Reset password email sent successfully to: {}", email);
        } catch (Exception e) {
            // Still don't leak details to the caller — log server-side only.
            logger.error("Failed to send reset password email to: {}", email, e);
            // Swallow rather than rethrow: an internal Keycloak hiccup shouldn't
            // let an attacker distinguish "user exists but email failed" from
            // "user doesn't exist". The controller's response stays generic.
            // If you need visibility into failures, alert on this log line
            // instead of surfacing it to the client.
        }
    }
}