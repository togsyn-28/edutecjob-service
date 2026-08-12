package com.togsyn.tech.service;

import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserRole;
import com.togsyn.tech.exception.KeycloakException;
import com.togsyn.tech.exception.RoleNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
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

import java.time.LocalDateTime;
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

    // TODO: wire to your actual KeycloakService once shared. Expected
    // contract below — see note at bottom of this file.
    private final KeycloakRoleSyncClient keycloakRoleSyncClient;

    /**
     * Reassigns a user's roles to exactly the requested set.
     *
     * @param actingUserId   the authenticated caller's user id (from JWT/SecurityContext),
     *                       NEVER taken from the request body — this is the IDOR fix.
     * @param targetUserId   the user whose roles are being changed (from request body).
     * @param callerIsAdmin  whether the authenticated caller holds an admin role.
     * @param requestedRoleCodes the full desired role code set.
     */
    @Transactional
    public void updateUserRoles(String actingUserId,
                                String targetUserId,
                                boolean callerIsAdmin,
                                List<String> requestedRoleCodes) {

        // --- Authorization (fixes VULN-ROLE-001 / 002 / 003) ---
        if (!callerIsAdmin && !actingUserId.equals(targetUserId)) {
            logger.warn("UpdateUserRoles :: blocked cross-user role change attempt. actingUserId={}, targetUserId={}",
                    actingUserId, targetUserId);
            throw new UnauthorizedAccessException(
                    "You are not authorized to change roles for another user.");
        }

        UserDetails user = userDetailsRepository.findByUserId(targetUserId);
        if (user == null) {
            // Fixes ROLE-009: was a bare RuntimeException landing on the
            // catch-all 500 handler. Now uses the existing typed exception
            // that already maps to 404 in GlobalExceptionHandler.
            throw new UserNotFoundException("User not found: " + targetUserId);
        }

        if (requestedRoleCodes == null || requestedRoleCodes.isEmpty()) {
            // Fixes ROLE-006: no validation preventing removal of all roles.
            throw new IllegalArgumentException("At least one role must remain assigned.");
        }

        List<Role> requestedRoles = resolveRoles(requestedRoleCodes);

        List<UserRole> existingAssignments = userRoleRepository.findAllByUserDetails(user);
        Set<Role> existingRoles = existingAssignments.stream()
                .map(UserRole::getRole)
                .collect(Collectors.toCollection(HashSet::new));

        Set<Role> requestedRoleSet = new HashSet<>(requestedRoles);

        List<Role> rolesToAdd = requestedRoleSet.stream()
                .filter(r -> !existingRoles.contains(r))
                .toList();

        List<Role> rolesToRemove = existingRoles.stream()
                .filter(r -> !requestedRoleSet.contains(r))
                .toList();

        if (rolesToAdd.isEmpty() && rolesToRemove.isEmpty()) {
            // Fixes ROLE-002 root cause: nothing changed, do not touch
            // Keycloak or the DB at all. Also makes accidental double-submits
            // (ROLE-007) idempotent instead of erroring.
            logger.info("UpdateUserRoles :: no-op, roles unchanged for user={}", targetUserId);
            return;
        }

        logger.info("UpdateUserRoles :: user={} adding={} removing={}",
                targetUserId,
                rolesToAdd.stream().map(Role::getRoleCode).toList(),
                rolesToRemove.stream().map(Role::getRoleCode).toList());

        // --- Keycloak update first, DB write second, with compensation ---
        // (matches the compensating-rollback pattern used in SignUpService)
        List<String> keycloakRolesAdded = new java.util.ArrayList<>();
        try {
            for (Role role : rolesToAdd) {
                String kcRole = KeycloakRoleMapper.toKeycloakRoleName(role.getRoleCode());
                keycloakRoleSyncClient.addRealmRoleToUser(targetUserId, kcRole);
                keycloakRolesAdded.add(kcRole);
            }
            for (Role role : rolesToRemove) {
                String kcRole = KeycloakRoleMapper.toKeycloakRoleName(role.getRoleCode());
                keycloakRoleSyncClient.removeRealmRoleFromUser(targetUserId, kcRole);
            }
        } catch (Exception ex) {
            // Compensate: undo any Keycloak roles we already added before
            // this failure, so Keycloak and DB never drift (fixes ROLE-004).
            logger.error("UpdateUserRoles :: Keycloak sync failed for user={}, compensating {} added roles",
                    targetUserId, keycloakRolesAdded.size(), ex);
            for (String addedRole : keycloakRolesAdded) {
                try {
                    keycloakRoleSyncClient.removeRealmRoleFromUser(targetUserId, addedRole);
                } catch (Exception compensationEx) {
                    logger.error("UpdateUserRoles :: compensation FAILED removing role={} for user={}. Manual reconciliation required.",
                            addedRole, targetUserId, compensationEx);
                }
            }
            throw new KeycloakException("Failed to synchronize roles with identity provider", ex);
        }

        // DB write — only reached if Keycloak succeeded, so a DB failure here
        // triggers @Transactional rollback of the DB side only. Keycloak roles
        // added above still need compensation in that case too:
        try {
            if (!rolesToRemove.isEmpty()) {
                userRoleRepository.deleteAllByUserDetailsAndRoleIn(user, rolesToRemove);
            }
            LocalDateTime now = LocalDateTime.now();
            for (Role role : rolesToAdd) {
                UserRole userRole = new UserRole();
                userRole.setUserDetails(user);
                userRole.setRole(role);
                userRole.setCreatedAt(now);
                userRole.setUpdatedAt(now);
                userRoleRepository.save(userRole);
            }
        } catch (Exception ex) {
            logger.error("UpdateUserRoles :: DB write failed after Keycloak succeeded for user={}, compensating Keycloak",
                    targetUserId, ex);
            for (String addedRole : keycloakRolesAdded) {
                try {
                    keycloakRoleSyncClient.removeRealmRoleFromUser(targetUserId, addedRole);
                } catch (Exception compensationEx) {
                    logger.error("UpdateUserRoles :: compensation FAILED removing role={} for user={}. Manual reconciliation required.",
                            addedRole, targetUserId, compensationEx);
                }
            }
            throw ex;
        }

        logger.info("UpdateUserRoles :: successfully updated roles for user={}", targetUserId);
    }

    private List<Role> resolveRoles(List<String> roleCodes) {
        return roleCodes.stream()
                .distinct()
                .map(code -> roleRepository.findByRoleCode(code)
                        .orElseThrow(() -> new RoleNotFoundException("Invalid role: " + code)))
                .toList();
    }

    /**
     * Minimal contract this service needs from your Keycloak integration.
     * Please share the actual KeycloakService/KeycloakAdminClient file so
     * this can be merged into your existing class (with its existing
     * service-account auth, once VULN-ROLE-004 is fixed there too) instead
     * of living as a separate interface.
     */
    public interface KeycloakRoleSyncClient {
        void addRealmRoleToUser(String userId, String keycloakRoleName);
        void removeRealmRoleFromUser(String userId, String keycloakRoleName);
    }
}