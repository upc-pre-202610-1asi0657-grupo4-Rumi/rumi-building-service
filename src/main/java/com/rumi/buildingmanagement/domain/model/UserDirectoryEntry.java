package com.rumi.buildingmanagement.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Local copy of the name and account status of a user of IAM (T10b), fed by UserProfileChanged, so the platform can
 * show the administrator of each building without calling IAM. Only the name: no email, phone or password.
 *
 * @param updatedAt when the event that wrote it occurred; an older event never overwrites a newer one
 */
public record UserDirectoryEntry(UUID userId, String fullName, String status, Instant updatedAt) {

    public UserDirectoryEntry {
        Objects.requireNonNull(userId, "userId is required");
        Objects.requireNonNull(fullName, "fullName is required");
        Objects.requireNonNull(status, "status is required");
        Objects.requireNonNull(updatedAt, "updatedAt is required");
    }
}
