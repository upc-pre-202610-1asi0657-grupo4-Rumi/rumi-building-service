package com.rumi.buildingmanagement.domain.service;

import java.util.Objects;

/**
 * A new invitation token and its hash. The token is given to the administrator once and never stored.
 */
public record GeneratedInvitationToken(String token, String hash) {

    public GeneratedInvitationToken {
        Objects.requireNonNull(token, "Token is required");
        Objects.requireNonNull(hash, "Token hash is required");
    }

    /** Never prints the token, so that it cannot leak into logs. */
    @Override
    public String toString() {
        return "GeneratedInvitationToken[hash=" + hash.substring(0, 8) + "...]";
    }
}
