package com.togsyn.tech.service;

import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserRole;
import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.exception.RoleNotFoundException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.repo.RoleRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.repo.UserRoleRepository;
import com.togsyn.tech.utility.KeycloakRoleMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserRoleService {

    private static final Logger logger = LoggerFactory.getLogger(UserRoleService.class);
    private final UserDetailsRepository userDetailsRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final KeycloakService keycloakService;

    @Transactional
    public void updateUserRoles(String userId, List<String> roles) {
        UserDetails user = userDetailsRepository.findByUserId(userId);
        if (user == null) {
            throw new UserNotFoundException("User not found: " + userId);
        }
        saveRoles(user, roles);
        userDetailsRepository.save(user);
    }

    private void saveRoles(UserDetails user, List<String> requestedRoleCodes) {
        if (requestedRoleCodes == null || requestedRoleCodes.isEmpty()) {
            throw new IllegalArgumentException("At least one role must remain assigned.");
        }
        List<Role> requestedRoles = requestedRoleCodes.stream().distinct().map(code -> roleRepository.findByRoleCode(code).orElseThrow(() -> new RoleNotFoundException("Invalid role: " + code))).toList();
        Set<Role> existingRoles = user.getUserRoles().stream().map(UserRole::getRole).collect(Collectors.toSet());
        Set<Role> requestedRoleSet = new HashSet<>(requestedRoles);
        List<Role> rolesToAdd = requestedRoleSet.stream().filter(r -> !existingRoles.contains(r)).toList();
        List<UserRole> assignmentsToRemove = user.getUserRoles().stream().filter(ur -> !requestedRoleSet.contains(ur.getRole())).toList();
        if (rolesToAdd.isEmpty() && assignmentsToRemove.isEmpty()) {
            logger.info("SaveRoles :: no-op, roles unchanged for userId:{}", user.getUserId());
            return;
        }
        logger.info("SaveRoles :: userId:{} adding={} removing={}", user.getUserId(), rolesToAdd.stream().map(Role::getRoleCode).toList(), assignmentsToRemove.stream().map(a -> a.getRole().getRoleCode()).toList());
        List<String> keycloakRolesAdded = new ArrayList<>();
        try {
            for (Role role : rolesToAdd) {
                String kcRole = KeycloakRoleMapper.toKeycloakRoleName(role.getRoleCode());
                keycloakService.addRealmRoleToUser(user.getUserId(), kcRole);
                keycloakRolesAdded.add(kcRole);
            }
            for (UserRole assignment : assignmentsToRemove) {
                String kcRole = KeycloakRoleMapper.toKeycloakRoleName(assignment.getRole().getRoleCode());
                keycloakService.removeRealmRoleFromUser(user.getUserId(), kcRole);
            }
        } catch (Exception ex) {
            logger.error("SaveRoles :: Keycloak sync failed for userId:{}, compensating {} added roles", user.getUserId(), keycloakRolesAdded.size(), ex);
            for (String addedRole : keycloakRolesAdded) {
                try {
                    keycloakService.removeRealmRoleFromUser(user.getUserId(), addedRole);
                } catch (Exception compensationEx) {
                    logger.error("SaveRoles :: compensation FAILED removing role={} for userId={}. " + "Manual reconciliation required.", addedRole, user.getUserId(), compensationEx);
                }
            }
            throw new KeycloakException("Failed to synchronize roles with identity provider", ex);
        }
        if (!assignmentsToRemove.isEmpty()) {
            userRoleRepository.deleteAll(assignmentsToRemove);
            user.getUserRoles().removeAll(assignmentsToRemove);
        }
        for (Role role : rolesToAdd) {
            UserRole userRole = new UserRole();
            userRole.setUserDetails(user);
            userRole.setRole(role);
            user.getUserRoles().add(userRole);
        }
    }
}
