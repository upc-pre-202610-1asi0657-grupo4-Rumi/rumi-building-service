package com.rumi.buildingmanagement.infrastructure.web;

import java.util.UUID;

/**
 * Reads the X-User-Id header set by the API gateway; a missing or malformed value gives 401.
 */
final class GatewayUserIds {

    private GatewayUserIds() {
    }

    static UUID parse(String header) {
        if (header == null || header.isBlank()) {
            throw new MissingUserIdException();
        }
        try {
            UUID userId = UUID.fromString(header.trim());
            // UUID.fromString accepts shortened forms such as "1-2-3-4-5"; only the canonical form is a real id.
            if (!userId.toString().equalsIgnoreCase(header.trim())) {
                throw new MissingUserIdException();
            }
            return userId;
        } catch (IllegalArgumentException malformed) {
            throw new MissingUserIdException();
        }
    }
}
