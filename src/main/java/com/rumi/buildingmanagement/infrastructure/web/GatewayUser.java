package com.rumi.buildingmanagement.infrastructure.web;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The user that rumi-api-gateway forwards in X-User-Id, X-Role and X-Building-Id after validating the JWT. The rules
 * of T11 (the same in every service):
 * <ul>
 *   <li>no identity, or a malformed one: 401 (the resolver);</li>
 *   <li>a building named by the request (path, query or body) that is not in the token: 403, checked before reading
 *       the database, so the answer does not tell whether the building exists;</li>
 *   <li>a resource found by its own id (a sensor) whose building is not in the token: 404, as if it did not
 *       exist;</li>
 *   <li>only ADMINISTRATOR and RESIDENT reach buildings (403 for any other role, such as a future PLATFORM_ADMIN);
 *       changes are for the ADMINISTRATOR of the building (403).</li>
 * </ul>
 */
record GatewayUser(UUID userId, String role, Set<UUID> buildingIds) {

    static final String USER_ID_HEADER = "X-User-Id";
    static final String ROLE_HEADER = "X-Role";
    static final String BUILDING_IDS_HEADER = "X-Building-Id";
    static final String ADMINISTRATOR = "ADMINISTRATOR";
    static final String RESIDENT = "RESIDENT";

    GatewayUser {
        buildingIds = Set.copyOf(buildingIds);
    }

    static GatewayUser from(String userIdHeader, String roleHeader, String buildingIdsHeader) {
        UUID userId = GatewayUserIds.parse(userIdHeader);
        String role = roleHeader == null ? "" : roleHeader.trim();
        return new GatewayUser(userId, role, parseBuildingIds(buildingIdsHeader));
    }

    /** Only ADMINISTRATOR and RESIDENT read building data. */
    void requireBuildingRole() {
        if (!ADMINISTRATOR.equals(role) && !RESIDENT.equals(role)) {
            throw BuildingAccessDeniedException.forRole();
        }
    }

    /** An ADMINISTRATOR or RESIDENT of that building: 403 otherwise, without reading the database. */
    void requireMemberOf(UUID buildingId) {
        requireBuildingRole();
        if (!buildingIds.contains(buildingId)) {
            throw BuildingAccessDeniedException.forBuilding(buildingId);
        }
    }

    /** The ADMINISTRATOR of that building. */
    void requireAdministratorOf(UUID buildingId) {
        requireMemberOf(buildingId);
        if (!ADMINISTRATOR.equals(role)) {
            throw BuildingAccessDeniedException.administratorOnly();
        }
    }

    /** Whether a resource of that building may be shown to the user (otherwise it answers 404). */
    boolean isMemberOf(UUID buildingId) {
        return (ADMINISTRATOR.equals(role) || RESIDENT.equals(role)) && buildingIds.contains(buildingId);
    }

    private static Set<UUID> parseBuildingIds(String header) {
        if (header == null || header.isBlank()) {
            return Set.of();
        }
        try {
            return Arrays.stream(header.split(","))
                    .map(String::trim)
                    .filter(value -> !value.isEmpty())
                    .map(UUID::fromString)
                    .collect(Collectors.toUnmodifiableSet());
        } catch (IllegalArgumentException malformed) {
            throw new MissingUserIdException();
        }
    }
}
