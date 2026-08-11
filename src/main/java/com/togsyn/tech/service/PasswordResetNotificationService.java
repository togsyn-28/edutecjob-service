package com.togsyn.tech.service;

import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.utility.KeycloakUtility;
import com.togsyn.tech.utility.LogMaskingUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(PasswordResetNotificationService.class);

    private final KeycloakUtility keycloakUtility;

    public PasswordResetNotificationService(KeycloakUtility keycloakUtility) {
        this.keycloakUtility = keycloakUtility;
    }

    /**
     * Runs off the request thread so the HTTP response to the client doesn't
     * wait on Keycloak's (SMTP-backed, potentially slow) execute-actions-email
     * call. This also closes a timing side-channel: previously a registered
     * email took several seconds longer to respond than an unregistered one,
     * which let an attacker infer account existence from response time alone
     * even though the response body was identical.
     */
    @Async("passwordResetExecutor")
    public void triggerAsync(String email) {
        String maskedEmail = LogMaskingUtil.maskEmail(email);
        try {
            keycloakUtility.sendPasswordResetEmail(email);
            logger.info("Reset password email dispatched successfully (async). email={}", maskedEmail);
        } catch (KeycloakException e) {
            // The HTTP response was already sent to the client by the time
            // this runs — there's no one left to notify. This log line is
            // the only signal a failure happened; wire it to an alert/metric
            // if silent failures here need to be caught operationally.
            logger.error("Failed to dispatch reset password email (async). email={}", maskedEmail, e);
        }
    }
}
