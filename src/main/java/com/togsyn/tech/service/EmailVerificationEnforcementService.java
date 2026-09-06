package com.togsyn.tech.service;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.utility.KeycloakUtility;
import com.togsyn.tech.utility.LogMaskingUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Grace-period hard block for email verification: a new LOCAL signup can log
 * in freely for the first 48 hours without verifying their email. This sweep
 * runs hourly and, for accounts past that window that still haven't
 * verified, sets Keycloak's VERIFY_EMAIL required action — which the
 * already-built login-page flow (see login-page.ts) surfaces as a hard block
 * with a resend-verification-email option. Google-federated accounts are
 * never touched (authProvider != LOCAL), and this only ever needs to run
 * once per account (emailVerificationEnforced flips to true regardless of
 * outcome), so re-running the sweep is cheap and idempotent.
 */
@Service
public class EmailVerificationEnforcementService {

    private static final Logger logger = LoggerFactory.getLogger(EmailVerificationEnforcementService.class);
    private static final String AUTH_PROVIDER_LOCAL = "LOCAL";
    private static final long GRACE_PERIOD_HOURS = 48;

    private final UserDetailsRepository userDetailsRepository;
    private final KeycloakUtility keycloakUtility;

    public EmailVerificationEnforcementService(UserDetailsRepository userDetailsRepository, KeycloakUtility keycloakUtility) {
        this.userDetailsRepository = userDetailsRepository;
        this.keycloakUtility = keycloakUtility;
    }

    @Scheduled(fixedRate = 60 * 60 * 1000L, initialDelay = 5 * 60 * 1000L)
    public void enforceExpiredGracePeriods() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(GRACE_PERIOD_HOURS);
        List<UserDetails> candidates = userDetailsRepository
                .findByAuthProviderAndEmailVerificationEnforcedFalseAndCreatedDateBefore(AUTH_PROVIDER_LOCAL, cutoff);

        if (candidates.isEmpty()) {
            return;
        }

        int enforced = 0;
        int alreadyVerified = 0;
        int failed = 0;
        for (UserDetails user : candidates) {
            String maskedEmail = LogMaskingUtil.maskEmail(user.getEmail());
            try {
                if (keycloakUtility.isEmailVerified(user.getUserId())) {
                    alreadyVerified++;
                } else {
                    keycloakUtility.enforceEmailVerification(user.getUserId());
                    enforced++;
                }
                // Either way this account is resolved — don't reprocess it.
                user.setEmailVerificationEnforced(true);
                userDetailsRepository.save(user);
            } catch (KeycloakException ex) {
                // Leave emailVerificationEnforced=false so this user is
                // retried on the next sweep instead of silently skipped.
                failed++;
                logger.error("Failed to process email verification grace period for user. email={}", maskedEmail, ex);
            }
        }
        logger.info("Email verification grace-period sweep complete. candidates={} enforced={} alreadyVerified={} failed={}",
                candidates.size(), enforced, alreadyVerified, failed);
    }
}
