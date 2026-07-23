package com.togsyn.tech.controller;
import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.service.AuthService;
import com.togsyn.tech.service.SignUpService;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.dto.ForgotPasswordRequest;

import java.util.List;
import java.util.Map;



@RestController
@RequestMapping("/api/auth")
@AllArgsConstructor
public class SignupController {
    private static final Logger logger = LoggerFactory.getLogger(SignupController.class);

    @Autowired
    private UserDetailsRepository userDetailsRepository;

    private  final AuthService authService;

    private final RoleRepository roleRepository;
    private final SignUpService signUpService;


    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody SignupRequestDTO request) {

        signUpService.signup(request);

        return ResponseEntity.ok(Map.of("message", "User registered successfully"));
    }


    @GetMapping("/roles")
    public List<Role> getRoles() {
        return roleRepository.findAll();
    }


    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody ForgotPasswordRequest request) {

        authService.sendResetPasswordEmail(request.getEmail());

        return ResponseEntity.ok(Map.of("message", "Password reset email sent"));
    }
}