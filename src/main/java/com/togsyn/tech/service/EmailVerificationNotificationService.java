package com.togsyn.tech.service;

import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.utility.KeycloakUtility;
import com.togsyn.tech.utility.LogMaskingUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailVerificationNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(EmailVerificationNotificationService.class);
    private final KeycloakUtility keycloakUtility;

    public EmailVerificationNotificationService(KeycloakUtility keycloakUtility) {
        this.keycloakUtility = keycloakUtility;
    }

    /**
     * Runs off the request thread for the same reason as
     * PasswordResetNotificationService.triggerAsync — signup/resend
     * shouldn't wait on Keycloak's SMTP-backed execute-actions-email call.
     */
    @Async("passwordResetExecutor")
    public void triggerAsync(String email) {
        String maskedEmail = LogMaskingUtil.maskEmail(email);
        try {
            keycloakUtility.sendVerificationEmail(email);
            logger.info("Verification email dispatched successfully (async). email={}", maskedEmail);
        } catch (KeycloakException e) {
            logger.error("Failed to dispatch verification email (async). email={}", maskedEmail, e);
        }
    }
}
