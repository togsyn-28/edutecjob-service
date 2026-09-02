package com.togsyn.tech.service;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.RateLimitExceededException;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.utility.LogMaskingUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);
    private final PasswordResetNotificationService passwordResetNotificationService;
    private final EmailVerificationNotificationService emailVerificationNotificationService;
    private final UserDetailsRepository userDetailsRepository;
    private final RateLimitService rateLimitService;

    public AuthService(PasswordResetNotificationService passwordResetNotificationService, EmailVerificationNotificationService emailVerificationNotificationService, UserDetailsRepository userDetailsRepository, RateLimitService rateLimitService) {
        this.passwordResetNotificationService = passwordResetNotificationService;
        this.emailVerificationNotificationService = emailVerificationNotificationService;
        this.userDetailsRepository = userDetailsRepository;
        this.rateLimitService = rateLimitService;
    }

    public void sendResetPasswordEmail(String email, String clientIp) {
        String maskedEmail = LogMaskingUtil.maskEmail(email);
        logger.info("Forgot password request received. email={}, ip={}", maskedEmail, clientIp);
        if (!rateLimitService.tryConsume(email, clientIp)) {
            logger.warn("Forgot password rate limit exceeded. email={}, ip={}", maskedEmail, clientIp);
            throw new RateLimitExceededException("Too many password reset requests. Please try again later.");
        }
        UserDetails user = userDetailsRepository.findByEmail(email);
        if (user == null) {
            logger.warn("Forgot password requested for unregistered email={} — " + "returning generic success to avoid user enumeration", maskedEmail);
            return;
        }
        logger.info("User found; dispatching Keycloak password reset asynchronously. email={}", maskedEmail);
        passwordResetNotificationService.triggerAsync(email);
        // Method returns immediately here in both branches (found/not-found)
        // — response timing no longer depends on Keycloak/SMTP latency.
    }

    /**
     * Shares the same rate limiter bucket as sendResetPasswordEmail — both
     * are "trigger a Keycloak email" actions with the same abuse profile,
     * not worth a separate limiter for now.
     */
    public void resendVerificationEmail(String email, String clientIp) {
        String maskedEmail = LogMaskingUtil.maskEmail(email);
        logger.info("Resend verification email request received. email={}, ip={}", maskedEmail, clientIp);
        if (!rateLimitService.tryConsume(email, clientIp)) {
            logger.warn("Resend verification rate limit exceeded. email={}, ip={}", maskedEmail, clientIp);
            throw new RateLimitExceededException("Too many verification email requests. Please try again later.");
        }
        UserDetails user = userDetailsRepository.findByEmail(email);
        if (user == null) {
            logger.warn("Resend verification requested for unregistered email={} — " + "returning generic success to avoid user enumeration", maskedEmail);
            return;
        }
        logger.info("User found; dispatching Keycloak verification email asynchronously. email={}", maskedEmail);
        emailVerificationNotificationService.triggerAsync(email);
    }
}