# rumi-building-service

Building Management service of **Rumi**, the structural monitoring platform by Kuntur Labs.

| | |
|---|---|
| Bounded context | Building Management |
| Port | `8081` |
| Database | `buildingsdb` (PostgreSQL) |
| Gateway routes | `/api/v1/buildings/**`, `/api/v1/sensors/**`, `/api/v1/invitations/**` |
| Base package | `com.rumi.buildingmanagement` |

## Purpose

Owns the buildings registered in Rumi, the IoT sensors installed in their zones, the invitations of each
building's administrator and the residents who accepted them.

## Origin

Extracted from the modular monolith
[`rumi-backend`](https://github.com/upc-pre-202610-1asi0657-grupo4-Rumi/rumi-backend) at commit
`rumi-backend@3ab07ec` (branch `develop`), with the history of this context preserved.
The state of the monolith before the decomposition is the tag
[`monolith-baseline`](https://github.com/upc-pre-202610-1asi0657-grupo4-Rumi/rumi-backend/tree/monolith-baseline).

## Endpoints

| Verb | Path | Description | User story | Status |
|---|---|---|---|---|
| POST | `/api/v1/buildings` | Register a building | US04 | implemented |
| GET | `/api/v1/buildings` | List the buildings of the token (optional `administratorUserId` filter among them) | US04 | implemented |
| GET | `/api/v1/buildings/{buildingId}` | Get a building | US04 | implemented |
| POST | `/api/v1/buildings/{buildingId}/sensors` | Register a sensor in a building | US08 | implemented |
| GET | `/api/v1/buildings/{buildingId}/sensors` | List the sensors of a building | US08 | implemented |
| PATCH | `/api/v1/sensors/{sensorId}/status` | Update the status of a sensor | US08 | implemented |
| POST | `/api/v1/invitations` | Invite a resident to a building | US06 | implemented |
| GET | `/api/v1/invitations?buildingId=` | List the invitations of a building | US06 | implemented |
| POST | `/api/v1/invitations/accept` | A resident accepts an invitation with its token | US06 | implemented |

Implemented functional endpoints: 9.

Rules:

- A building is created as `PENDING_SENSORS`. It becomes `ACTIVE` when its first sensor becomes `ACTIVE`.
- A sensor is created as `PENDING`. `PATCH /api/v1/sensors/{sensorId}/status` accepts `PENDING`, `ACTIVE`
  or `INACTIVE`; it activates sensors by hand until readings arrive by messaging.
- The administrator of a new building is the signed-in user: `POST /api/v1/buildings` takes it from the
  `X-User-Id` header that the API gateway sets from the token, never from the body (an `administratorUserId`
  sent in the body is ignored). Without a valid `X-User-Id` the answer is `401`; with an `X-Role` other than
  `ADMINISTRATOR`, `403`.
- Registering a building publishes `BuildingRegistered` (see [Events](#events)). IAM then adds the building
  to the administrator, and the frontend gets a token with the new building from
  `POST /api/v1/users/me/token` (rumi-iam-service).

### Access to a building (T11)

The API gateway validates the JWT and sets `X-User-Id`, `X-Role` and `X-Building-Id` (the buildings of the token).
The service checks them on every building and sensor route (defence in depth), with the same rules as the other
services:

| Case | Answer |
|---|---|
| No `X-User-Id`, or a malformed identity | `401` |
| The building of the path is not in `X-Building-Id` | `403`, checked before reading the database: it does not tell whether the building exists |
| A sensor (by its id) of a building that is not in the token | `404`, as if it did not exist |
| A role other than `ADMINISTRATOR` or `RESIDENT` | `403` |
| A `RESIDENT` registering a sensor or changing its status | `403` (the gateway already sends `403`) |

| Route | ADMINISTRATOR of the building | RESIDENT of the building |
|---|---|---|
| `GET /api/v1/buildings` | only the buildings of its token | only the buildings of its token |
| `GET /api/v1/buildings/{id}`, `GET …/sensors` | yes | yes |
| `POST …/sensors`, `PATCH /api/v1/sensors/{id}/status` | yes | no |

**Contract change (T11):** `GET /api/v1/buildings` used to list every building to any user. It now lists only the
buildings of the token; `administratorUserId` still filters, among them. Right after registering a building or
accepting an invitation, the frontend must reissue the token (`POST /api/v1/users/me/token`) before reading the
building, or it gets `403`.

Errors are RFC 7807 problem details (`application/problem+json`): `400` for invalid input
(with an `errors` object, one message per invalid field), `401` without a signed-in user, `403` when the
user does not have the role or the building, `404` for an unknown building, sensor or invitation, `409` and
`410` for invitations (see below).

## Invitations (US06)

1. **The administrator invites.** `POST /api/v1/invitations` with `{"buildingId", "occupancy": "OWNER" | "TENANT"}`.
   Only the administrator of that building can invite (`X-User-Id`; another administrator gets `403`, a
   resident `403`). The answer carries `token` and `invitationUrl` (`<INVITATION_BASE_URL>#token=<token>`),
   **only this once**: the token is 32 random bytes and only its SHA-256 is stored. The administrator shares
   the link, for example by WhatsApp or as a QR code. The token is in the URL fragment, so browsers do not send
   it to any server or access log.
2. **The invitation lasts 7 days** (`INVITATION_TTL`). After that it reads as `EXPIRED`.
3. **The resident accepts.** A `RESIDENT` (created with `POST /api/v1/authentication/resident-sign-up` in
   rumi-iam-service) calls `POST /api/v1/invitations/accept` with `{"token"}`. In one transaction the
   invitation becomes `USED`, the resident joins the building (`building_residents`) and
   `ResidentJoinedBuilding` goes to the outbox.
4. **IAM links the resident**, and the frontend gets a token with the building from
   `POST /api/v1/users/me/token`, retrying briefly.

| Accept | Answer |
|---|---|
| Valid token, first time | `200` `{buildingId, occupancy, joinedAt}` |
| Same resident, same token again | `200`, same membership, no new event |
| Token used by another user | `409` `The invitation has already been used` |
| The resident already belongs to the building | `409`; the invitation stays unused |
| Token expired | `410` `The invitation has expired` |
| Unknown token | `404` `Invitation not found` |
| User is not a `RESIDENT`, or no user | `403` / `401` |

Two acceptances of the same token at the same time are serialized by a row lock: one membership, one event.
The list of invitations (`GET`) is only for the building's administrator and never shows tokens. Tokens never
reach the logs. Pending: revoking an invitation, removing a resident (`ResidentLeftBuilding`) and sending the
invitation by email.

### Databases created before this change

The old `resident_invitations` kept readable codes. They cannot be accepted and must not be kept, so the
migration deletes them and drops the column (`docker compose down -v` also recreates the database):

```sql
DELETE FROM resident_invitations;
ALTER TABLE resident_invitations DROP COLUMN code;
ALTER TABLE resident_invitations
    ADD COLUMN occupancy  varchar(10) NOT NULL CHECK (occupancy IN ('OWNER', 'TENANT')),
    ADD COLUMN token_hash varchar(64) NOT NULL UNIQUE,
    ADD COLUMN invited_by uuid        NOT NULL,
    ADD COLUMN expires_at timestamp   NOT NULL,
    ADD COLUMN used_at    timestamp,
    ADD COLUMN used_by    uuid;
CREATE TABLE building_residents (
    building_id   uuid        NOT NULL REFERENCES buildings (id),
    user_id       uuid        NOT NULL,
    occupancy     varchar(10) NOT NULL CHECK (occupancy IN ('OWNER', 'TENANT')),
    invitation_id uuid        NOT NULL REFERENCES resident_invitations (id),
    joined_at     timestamp   NOT NULL,
    PRIMARY KEY (building_id, user_id)
);
```

## Events

Building publishes its integration events with a **transactional outbox**: this is decision **D3.9**
applied to this service. The event is stored in `outbox_events` in the same transaction as the building,
so it is never lost when RabbitMQ is down, and a relay publishes it afterwards.

| Event | Exchange (topic, durable) | Routing key | Status |
|---|---|---|---|
| `BuildingRegistered` | `rumi.building-management.events` | `building-management.building.registered` | published |
| `ResidentJoinedBuilding` | `rumi.building-management.events` | `building-management.resident.joined` | published |

`BuildingRegistered` (JSON, `content-type: application/json`, AMQP `messageId` = `eventId`):

```json
{
  "eventId": "3b1f0c7e-9d2a-4e5b-8c6d-1a2b3c4d5e6f",
  "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
  "administratorId": "c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f",
  "occurredAt": "2026-11-28T06:02:00Z"
}
```

`ResidentJoinedBuilding`:

```json
{
  "eventId": "5d2e8a1c-7b3f-4c6d-9e0a-1b2c3d4e5f60",
  "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
  "residentId": "d4e5f6a7-b8c9-4d0e-9f1a-2b3c4d5e6f70",
  "invitationId": "b7e6d5c4-3a2b-4c1d-9e8f-7a6b5c4d3e2f",
  "occupancy": "OWNER",
  "occurredAt": "2026-11-29T10:00:00Z"
}
```

How the relay works:

- Every `OUTBOX_RELAY_INTERVAL` (2 s) it locks up to 50 due events with `SELECT ... FOR UPDATE SKIP LOCKED`,
  so several instances never publish the same event, and publishes each one with **publisher confirms**.
  The message is *mandatory*: if no queue is bound yet (IAM has never started) the broker returns it and it
  stays in the outbox.
- A failed attempt is recorded (`attempts`, `last_error`) and retried with exponential backoff: 5 s, 10 s,
  20 s... up to 10 min. After 10 attempts the event is marked as failed (`failed_at`), no longer retried,
  and logged as an error.
- Delivery is **at least once**: consumers discard repeated events by `eventId` (IAM keeps
  `processed_events`).
- Events published more than `OUTBOX_RETENTION` (7 days) ago are deleted every day at 03:00. Failed events
  are kept for inspection.

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Invalid request content.",
  "instance": "/api/v1/buildings",
  "errors": { "name": "must not be blank" }
}
```

## API documentation

- Swagger UI: <http://localhost:8081/swagger-ui.html>
- OpenAPI spec: <http://localhost:8081/v3/api-docs>
- Exported spec: [`docs/openapi.json`](docs/openapi.json)

Start the service (the `dev` profile is enough) and open Swagger UI in the browser. Every operation
has a description and an example for its request, its responses and its errors.

## Run

The repository includes the Maven wrapper, so only JDK 21 is required. Use `mvnw.cmd` on Windows.

### Development profile (no external infrastructure)

```sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

or, with the packaged jar:

```sh
./mvnw package
java -jar target/rumi-building-service-0.1.0.jar --spring.profiles.active=dev
```

The `dev` profile uses an in-memory H2 database that is created on startup and lost on shutdown.
It needs no RabbitMQ: the outbox relay runs, but it only logs the events (`rumi.messaging.enabled=false`).
It loads sample data with fixed identifiers, shared with the sample data of the other Rumi services:

| Resource | Id | Data |
|---|---|---|
| Building | `7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d` | Torre Miraflores, Av. Larco 1234, Miraflores, `ACTIVE` |
| Sensor | `5d1c2f0e-8f4a-4a53-9a7e-0f3b1c9d7a11` | zone `FLOOR-3-NORTH`, `ACCELEROMETER`, `ACTIVE` |

```sh
# Called directly, without the gateway, send the identity headers yourself (the demo administrator):
curl http://localhost:8081/api/v1/buildings/7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d \
  -H "X-User-Id: c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f" -H "X-Role: ADMINISTRATOR" \
  -H "X-Building-Id: 7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d"

curl -X POST http://localhost:8081/api/v1/buildings \
  -H "Content-Type: application/json" \
  -H "X-User-Id: c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f" -H "X-Role: ADMINISTRATOR" \
  -d '{"name":"Torre Barranco","address":"Av. Grau 456, Barranco","floors":10,"constructionYear":2019,"units":40}'
```

### Default profile (PostgreSQL)

Requirements: JDK 21, PostgreSQL and RabbitMQ. Create the database and its tables with
[`docs/schema.sql`](docs/schema.sql) (Hibernate runs with `ddl-auto=validate`, the tables must exist,
`outbox_events` included).

```sh
./mvnw spring-boot:run
```

| Variable | Default |
|---|---|
| `SERVER_PORT` | `8081` |
| `BUILDING_DB_URL` | `jdbc:postgresql://localhost:5432/buildingsdb` |
| `BUILDING_DB_USERNAME` | `postgres` |
| `BUILDING_DB_PASSWORD` | `postgres` |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | `localhost` / `5672` |
| `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | `guest` / `guest` |
| `MESSAGING_ENABLED` | `true` (`false`: the relay only logs the events) |
| `OUTBOX_RELAY_ENABLED` | `true` (`false`: events stay in the outbox) |
| `OUTBOX_RELAY_INTERVAL` | `PT2S` |
| `OUTBOX_RETENTION` | `P7D` |
| `INVITATION_TTL` | `P7D`: how long an invitation can be accepted |
| `INVITATION_BASE_URL` | `http://localhost:4200/invitacion`: page of the frontend that opens `#token=` links |

## Test

```sh
./mvnw test
```

Unit and web tests run in memory. The Cucumber scenarios, the outbox relay tests (PostgreSQL, for
`FOR UPDATE SKIP LOCKED` and `jsonb`) and the RabbitMQ publisher tests start their own containers with
Testcontainers, so Docker must be running; they do not use the PostgreSQL or RabbitMQ of Docker Compose.

## Structure

```
com.rumi.buildingmanagement
├── application                  use cases
├── domain
│   ├── event                    BuildingRegistered, ResidentJoinedBuilding and the BuildingEventOutbox port
│   ├── model                    Building, BuildingProfile, Sensor, ResidentInvitation, BuildingResident, enums
│   ├── repository               repository ports
│   └── service                  InvitationTokenGenerator port
└── infrastructure
    ├── config                   clock
    ├── invitation               SecureRandom tokens and their SHA-256
    ├── messaging
    │   ├── outbox               outbox_events, relay, cleanup, logging publisher of the dev profile
    │   └── rabbitmq             exchange and publisher with confirms
    ├── persistence              JPA adapters
    ├── seed                     sample data of the dev profile
    └── web                      REST controllers, DTOs, error handling, OpenAPI configuration
```
