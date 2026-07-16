package com.togsyn.tech.controller;
import com.togsyn.tech.dto.SignupRequestDTO;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserRole;
import com.togsyn.tech.exception.UserAlreadyExistsException;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.service.AuthService;
import com.togsyn.tech.utility.KeycloakUtility;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.dto.ForgotPasswordRequest;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;



@RestController
@RequestMapping("/api/auth")
public class SignupController {
    private static final Logger logger = LoggerFactory.getLogger(SignupController.class);
    @Autowired
    private UserDetailsRepository userDetailsRepository;

    @Autowired
    private  AuthService authService;

    @Autowired
    private RoleRepository roleRepository;


    @Autowired
    private KeycloakUtility keycloakUtility;

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody SignupRequestDTO request) {
        logger.info("SIGNUP API HIT");
        logger.info("Roles received: {}", request.getRole());
        logger.info("Signup request received for email:{}",request.getEmail());
        UserDetails existingUser = userDetailsRepository.findByEmail(request.getEmail());
        if (existingUser != null) {
            logger.error("Signup attempted with existing email:{}",request.getEmail());
            throw new UserAlreadyExistsException("Email already exists");

        }
        UserDetails newUser = new UserDetails();

        newUser. setFirstName(request.getFirstName());
        newUser. setLastName(request.getLastName());
        newUser.setPhone(request.getPhone());
        newUser.setEmail(request.getEmail());
        List<UserRole> userRoleList = new ArrayList<>();

        for (String roleCode : request.getRole()) {

            Role role = roleRepository.findByRoleCode(roleCode)
                    .orElseThrow(() ->
                            new RuntimeException("Role not found: " + roleCode));

            UserRole userRole = new UserRole();
            userRole.setUserDetails(newUser);
            userRole.setRole(role);

            userRoleList.add(userRole);
        }
newUser.setUserRole(userRoleList);

        try {
            String token = keycloakUtility.getAdminToken();

            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            headers.setContentType(MediaType.APPLICATION_JSON);

            // ✅ Step 3: Prepare Keycloak user payload
            Map<String, Object> user = new HashMap<>();
            user.put("username", request.getEmail());
            user.put("email", request.getEmail());
            user.put("enabled", true);
            user.put("firstName", request.getFirstName());
            user.put("lastName",request.getLastName());
            user.put("credentials", List.of(Map.of(
                    "type", "password",
                    "value", request.getPassword(),
                    "temporary", false
            )));

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(user, headers);

            RestTemplate restTemplate = new RestTemplate();
            ResponseEntity<String> response =  restTemplate.postForEntity(
                    "http://localhost:8084/admin/realms/togsyn/users",
                    entity,
                    String.class
            );
            String location = response.getHeaders().getFirst("Location");
            String userId = location != null ? location.substring(location.lastIndexOf("/") + 1) : null;
            newUser.setUserId(userId);
            UserDetails savedUser = userDetailsRepository.save(newUser);

            logger.info(
                    "User registered successfully. userId:{} email:{}",
                    savedUser.getUserId(),
                    savedUser.getEmail());

            return ResponseEntity.ok(
                    Map.of(
                            "message",
                            "User registered successfully"
                    )
            );
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/roles")
    public List<Role> getRoles() {
        return roleRepository.findAll();
    }


    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(
            @RequestBody ForgotPasswordRequest request) {

        authService.sendResetPasswordEmail(
                request.getEmail());

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Password reset email sent"));
    }



}