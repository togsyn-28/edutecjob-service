package com.togsyn.tech.service;


import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.UserNotFoundException;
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
    public void sendResetPasswordEmail(String email) {
        logger.info("Forgot password request received for email:{}", email);
        UserDetails user = userDetailsRepository.findByEmail(email);
        if(user == null) {
            logger.warn("Forgot password requested for unregistered email:{}",email);
            throw new UserNotFoundException("Email is not registered");
        }
        try {
            keycloakService.sendPasswordResetEmail(email);
            logger.info("Reset password email sent successfully to:{}", email);
        } catch (Exception e) {
            logger.error("Failed to send reset password email to:{}",email,e);
            throw new RuntimeException("Unable to send reset password email");
        }

    }

}
