package com.rumi.buildingmanagement.infrastructure.persistence;

import com.rumi.buildingmanagement.domain.model.UserDirectoryEntry;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_directory")
public class UserDirectoryJpaEntity {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserDirectoryJpaEntity() {
    }

    UserDirectoryJpaEntity(UserDirectoryEntry entry) {
        this.userId = entry.userId();
        this.fullName = entry.fullName();
        this.status = entry.status();
        this.updatedAt = entry.updatedAt();
    }

    UserDirectoryEntry toDomain() {
        return new UserDirectoryEntry(userId, fullName, status, updatedAt);
    }
}
