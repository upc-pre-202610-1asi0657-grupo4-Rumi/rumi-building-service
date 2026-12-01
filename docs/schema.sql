-- Schema of buildingsdb (PostgreSQL), the database of rumi-building-service.
-- The default profile runs Hibernate with ddl-auto=validate, so these tables must exist.
-- Create the database first:  CREATE DATABASE buildingsdb;

CREATE TABLE buildings (
    id                    uuid         PRIMARY KEY,
    name                  varchar(100) NOT NULL,
    address               varchar(200) NOT NULL,
    floors                integer      NOT NULL,
    construction_year     integer      NOT NULL,
    units                 integer      NOT NULL,
    status                varchar(30)  NOT NULL CHECK (status IN ('PENDING_SENSORS', 'ACTIVE')),
    administrator_user_id uuid         NOT NULL
);

CREATE TABLE sensors (
    id          uuid        PRIMARY KEY,
    building_id uuid        NOT NULL REFERENCES buildings (id),
    zone        varchar(50) NOT NULL,
    type        varchar(20) NOT NULL CHECK (type IN ('ACCELEROMETER', 'INCLINOMETER')),
    status      varchar(20) NOT NULL CHECK (status IN ('PENDING', 'ACTIVE', 'INACTIVE'))
);

-- Invitations of the building's administrator (US06). Only the SHA-256 of the single-use token is stored.
CREATE TABLE resident_invitations (
    id          uuid        PRIMARY KEY,
    building_id uuid        NOT NULL REFERENCES buildings (id),
    occupancy   varchar(10) NOT NULL CHECK (occupancy IN ('OWNER', 'TENANT')),
    token_hash  varchar(64) NOT NULL UNIQUE,
    invited_by  uuid        NOT NULL,
    status      varchar(20) NOT NULL CHECK (status IN ('PENDING', 'USED', 'EXPIRED')),
    created_at  timestamp   NOT NULL,
    expires_at  timestamp   NOT NULL,
    used_at     timestamp,
    used_by     uuid
);

-- Residents of each building: a RESIDENT user who accepted an invitation (US06). Users live in IAM: no foreign key.
CREATE TABLE building_residents (
    building_id   uuid        NOT NULL REFERENCES buildings (id),
    user_id       uuid        NOT NULL,
    occupancy     varchar(10) NOT NULL CHECK (occupancy IN ('OWNER', 'TENANT')),
    invitation_id uuid        NOT NULL REFERENCES resident_invitations (id),
    joined_at     timestamp   NOT NULL,
    PRIMARY KEY (building_id, user_id)
);

CREATE INDEX sensors_building_id_idx ON sensors (building_id);
CREATE INDEX resident_invitations_building_id_idx ON resident_invitations (building_id);

-- Transactional outbox (decision D3.9). Each event is written in the same transaction as the change of the
-- building and published later by the relay, so an event is never lost when RabbitMQ is down.
-- Pending: published_at and failed_at are NULL. The relay locks due rows with FOR UPDATE SKIP LOCKED.
CREATE TABLE outbox_events (
    id              uuid          PRIMARY KEY,
    event_id        uuid          NOT NULL UNIQUE,
    aggregate_id    uuid          NOT NULL,
    event_type      varchar(100)  NOT NULL,
    payload         jsonb         NOT NULL,
    occurred_at     timestamp     NOT NULL,
    published_at    timestamp,
    attempts        integer       NOT NULL DEFAULT 0,
    last_error      varchar(1000),
    next_attempt_at timestamp     NOT NULL,
    failed_at       timestamp
);

CREATE INDEX outbox_events_pending_idx ON outbox_events (next_attempt_at)
    WHERE published_at IS NULL AND failed_at IS NULL;
CREATE INDEX outbox_events_published_at_idx ON outbox_events (published_at)
    WHERE published_at IS NOT NULL;

-- Events of other services already applied, by eventId (delivered at least once). T10b.
CREATE TABLE processed_events (
    event_id     uuid         PRIMARY KEY,
    event_type   varchar(100) NOT NULL,
    processed_at timestamp    NOT NULL
);

-- Local copy of the name and account status of the users of IAM (T10b), fed by UserProfileChanged, for the platform
-- list of buildings (administrator). Only the name: no email, phone or password. updated_at is when the event occurred.
CREATE TABLE user_directory (
    user_id    uuid         PRIMARY KEY,
    full_name  varchar(150) NOT NULL,
    status     varchar(20)  NOT NULL,
    updated_at timestamp    NOT NULL
);

-- Local copy of the latest subscription of each building in Billing (T10b), fed by SubscriptionChanged. "Active" is
-- computed at read time (status ACTIVE and expires_at in the future): Billing does not store the expiry at once.
CREATE TABLE building_subscriptions (
    building_id     uuid        PRIMARY KEY,
    subscription_id uuid        NOT NULL,
    plan_code       varchar(20) NOT NULL,
    status          varchar(20) NOT NULL,
    starts_at       timestamp,
    expires_at      timestamp,
    updated_at      timestamp   NOT NULL
);
