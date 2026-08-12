package com.togsyn.tech.utility;


/**
 * Normalizes DB-stored role codes (e.g. "role_student") into the
 * canonical Keycloak realm role name (e.g. "student").
 *
 * Root cause of ROLE-001: role codes were persisted with a legacy
 * "role_" prefix at some point, but Keycloak realm roles were created
 * WITHOUT that prefix. This mapper is the single normalization point
 * so both the DB write and the Keycloak write agree on the same role
 * during assignment/removal, without requiring a destructive DB
 * migration of existing roleCode values.
 *
 * If/when historical data is migrated to drop the "role_" prefix,
 * this becomes a no-op passthrough and can be safely deleted.
 */
public final class KeycloakRoleMapper {

    private static final String LEGACY_PREFIX = "role_";

    private KeycloakRoleMapper() {
    }

    public static String toKeycloakRoleName(String dbRoleCode) {
        if (dbRoleCode == null) {
            return null;
        }
        String normalized = dbRoleCode.trim().toLowerCase();
        if (normalized.startsWith(LEGACY_PREFIX)) {
            normalized = normalized.substring(LEGACY_PREFIX.length());
        }
        return normalized;
    }
}