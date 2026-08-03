package com.togsyn.tech.dto;

/**
 * Used by GET /api/auth/roles instead of returning the Role entity directly.
 * Prevents accidental exposure of internal columns and avoids potential
 * Hibernate lazy-loading serialization issues if Role ever gains relations.
 */
public record RoleDTO(Long roleId, String roleName, String roleCode) {
}