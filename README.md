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

Owns the buildings registered in Rumi, the IoT sensors installed in their zones and the
invitation codes that let residents join a building.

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
| GET | `/api/v1/buildings` | List buildings (optional `administratorUserId` filter) | US04 | implemented |
| GET | `/api/v1/buildings/{buildingId}` | Get a building | US04 | implemented |
| POST | `/api/v1/buildings/{buildingId}/sensors` | Register a sensor in a building | US08 | implemented |
| GET | `/api/v1/buildings/{buildingId}/sensors` | List the sensors of a building | US08 | implemented |
| PATCH | `/api/v1/sensors/{sensorId}/status` | Update the status of a sensor | US08 | implemented |
| POST | `/api/v1/invitations` | Invite a resident to a building | US06 | implemented |
| GET | `/api/v1/invitations?buildingId=` | List the invitations of a building | US06 | implemented |

Implemented functional endpoints: 8 of the 8 planned for this service.

Rules:

- A building is created as `PENDING_SENSORS`. It becomes `ACTIVE` when its first sensor becomes `ACTIVE`.
- A sensor is created as `PENDING`. `PATCH /api/v1/sensors/{sensorId}/status` accepts `PENDING`, `ACTIVE`
  or `INACTIVE`; it activates sensors by hand until readings arrive by messaging.
- An invitation is created as `PENDING` with a unique random code such as `RUMI-7K2M9QXD`.
- The administrator of a new building is the signed-in user: `POST /api/v1/buildings` takes it from the
  `X-User-Id` header that the API gateway sets from the token, never from the body (an `administratorUserId`
  sent in the body is ignored). Without a valid `X-User-Id` the answer is `401`; with an `X-Role` other than
  `ADMINISTRATOR`, `403`.
- Registering a building publishes `BuildingRegistered` (see [Events](#events)). IAM then adds the building
  to the administrator, and the frontend gets a token with the new building from
  `POST /api/v1/users/me/token` (rumi-iam-service).

Errors are RFC 7807 problem details (`application/problem+json`): `400` for invalid input
(with an `errors` object, one message per invalid field), `401` without a signed-in user, `403` when the
user is not an administrator and `404` for an unknown building or sensor.

## Events

Building publishes its integration events with a **transactional outbox**: this is decision **D3.9**
applied to this service. The event is stored in `outbox_events` in the same transaction as the building,
so it is never lost when RabbitMQ is down, and a relay publishes it afterwards.

| Event | Exchange (topic, durable) | Routing key | Status |
|---|---|---|---|
| `BuildingRegistered` | `rumi.building-management.events` | `building-management.building.registered` | published |
| `ResidentJoinedBuilding` | `rumi.building-management.events` | `building-management.resident.joined` | contract only: needs the invitation acceptance flow, pending |

`BuildingRegistered` (JSON, `content-type: application/json`, AMQP `messageId` = `eventId`):

```json
{
  "eventId": "3b1f0c7e-9d2a-4e5b-8c6d-1a2b3c4d5e6f",
  "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
  "administratorId": "c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f",
  "occurredAt": "2026-11-28T06:02:00Z"
}
```

`ResidentJoinedBuilding` (planned): `{"eventId", "buildingId", "residentId", "invitationId", "occurredAt"}`.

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
curl http://localhost:8081/api/v1/buildings/7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d

# Called directly, without the gateway, send the identity headers yourself:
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
│   ├── event                    BuildingRegistered and the BuildingEventOutbox port
│   ├── model                    Building, BuildingProfile, Sensor, ResidentInvitation and their enums
│   ├── repository               repository ports
│   └── service                  InvitationCodeGenerator port
└── infrastructure
    ├── config                   clock
    ├── invitation               random invitation code generator
    ├── messaging
    │   ├── outbox               outbox_events, relay, cleanup, logging publisher of the dev profile
    │   └── rabbitmq             exchange and publisher with confirms
    ├── persistence              JPA adapters
    ├── seed                     sample data of the dev profile
    └── web                      REST controllers, DTOs, error handling, OpenAPI configuration
```
