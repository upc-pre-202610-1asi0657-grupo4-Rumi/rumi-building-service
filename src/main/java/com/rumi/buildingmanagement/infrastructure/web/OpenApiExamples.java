package com.rumi.buildingmanagement.infrastructure.web;

/**
 * Example payloads shown in the OpenAPI documentation.
 */
final class OpenApiExamples {

    static final String PROBLEM_JSON = "application/problem+json";

    static final String BUILDING_REQUEST = """
            {
              "name": "Torre Miraflores",
              "address": "Av. Larco 1234, Miraflores",
              "floors": 12,
              "constructionYear": 2015,
              "units": 48
            }""";

    static final String BUILDING_RESPONSE = """
            {
              "id": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
              "name": "Torre Miraflores",
              "address": "Av. Larco 1234, Miraflores",
              "floors": 12,
              "constructionYear": 2015,
              "units": 48,
              "status": "PENDING_SENSORS",
              "administratorUserId": "c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f"
            }""";

    static final String BUILDING_LIST_RESPONSE = """
            [
              {
                "id": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
                "name": "Torre Miraflores",
                "address": "Av. Larco 1234, Miraflores",
                "floors": 12,
                "constructionYear": 2015,
                "units": 48,
                "status": "ACTIVE",
                "administratorUserId": "c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f"
              }
            ]""";

    static final String INVALID_ADMINISTRATOR_ID_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Failed to convert 'administratorUserId' with value: 'not-a-uuid'",
              "instance": "/api/v1/buildings"
            }""";

    static final String BUILDING_NOT_FOUND_ERROR = """
            {
              "type": "about:blank",
              "title": "Not Found",
              "status": 404,
              "detail": "Building 7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d was not found",
              "instance": "/api/v1/buildings/7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d"
            }""";

    static final String INVALID_BUILDING_ID_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Failed to convert 'buildingId' with value: 'not-a-uuid'",
              "instance": "/api/v1/buildings/not-a-uuid"
            }""";

    static final String MISSING_USER_ID_ERROR = """
            {
              "type": "about:blank",
              "title": "Unauthorized",
              "status": 401,
              "detail": "The request has no valid X-User-Id header from the API gateway",
              "instance": "/api/v1/buildings"
            }""";

    static final String NOT_ADMINISTRATOR_ERROR = """
            {
              "type": "about:blank",
              "title": "Forbidden",
              "status": 403,
              "detail": "This action is only for administrators",
              "instance": "/api/v1/buildings"
            }""";

    static final String BUILDING_VALIDATION_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Invalid request content.",
              "instance": "/api/v1/buildings",
              "errors": {
                "floors": "must be greater than or equal to 1",
                "name": "must not be blank"
              }
            }""";

    static final String BUILDING_MALFORMED_BODY = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Failed to read request",
              "instance": "/api/v1/buildings"
            }""";

    static final String SENSOR_REQUEST = """
            {
              "zone": "FLOOR-3-NORTH",
              "type": "ACCELEROMETER"
            }""";

    static final String SENSOR_RESPONSE = """
            {
              "id": "5d1c2f0e-8f4a-4a53-9a7e-0f3b1c9d7a11",
              "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
              "zone": "FLOOR-3-NORTH",
              "type": "ACCELEROMETER",
              "status": "PENDING"
            }""";

    static final String SENSOR_LIST_RESPONSE = """
            [
              {
                "id": "5d1c2f0e-8f4a-4a53-9a7e-0f3b1c9d7a11",
                "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
                "zone": "FLOOR-3-NORTH",
                "type": "ACCELEROMETER",
                "status": "ACTIVE"
              },
              {
                "id": "9e8d7c6b-5a4f-4e3d-8c2b-1a0f9e8d7c6b",
                "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
                "zone": "ROOF-SOUTH",
                "type": "INCLINOMETER",
                "status": "PENDING"
              }
            ]""";

    static final String SENSOR_LIST_INVALID_BUILDING_ID_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Failed to convert 'buildingId' with value: 'not-a-uuid'",
              "instance": "/api/v1/buildings/not-a-uuid/sensors"
            }""";

    static final String SENSOR_VALIDATION_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Invalid request content.",
              "instance": "/api/v1/buildings/7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d/sensors",
              "errors": {
                "zone": "must not be blank"
              }
            }""";

    static final String SENSOR_BUILDING_NOT_FOUND_ERROR = """
            {
              "type": "about:blank",
              "title": "Not Found",
              "status": 404,
              "detail": "Building 7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d was not found",
              "instance": "/api/v1/buildings/7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d/sensors"
            }""";

    static final String SENSOR_STATUS_REQUEST = """
            {
              "status": "ACTIVE"
            }""";

    static final String SENSOR_ACTIVE_RESPONSE = """
            {
              "id": "5d1c2f0e-8f4a-4a53-9a7e-0f3b1c9d7a11",
              "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
              "zone": "FLOOR-3-NORTH",
              "type": "ACCELEROMETER",
              "status": "ACTIVE"
            }""";

    static final String SENSOR_STATUS_VALIDATION_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Invalid request content.",
              "instance": "/api/v1/sensors/5d1c2f0e-8f4a-4a53-9a7e-0f3b1c9d7a11/status",
              "errors": {
                "status": "must not be null"
              }
            }""";

    static final String SENSOR_STATUS_UNKNOWN_VALUE_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Failed to read request",
              "instance": "/api/v1/sensors/5d1c2f0e-8f4a-4a53-9a7e-0f3b1c9d7a11/status"
            }""";

    static final String SENSOR_NOT_FOUND_ERROR = """
            {
              "type": "about:blank",
              "title": "Not Found",
              "status": 404,
              "detail": "Sensor 5d1c2f0e-8f4a-4a53-9a7e-0f3b1c9d7a11 was not found",
              "instance": "/api/v1/sensors/5d1c2f0e-8f4a-4a53-9a7e-0f3b1c9d7a11/status"
            }""";

    static final String INVITATION_REQUEST = """
            {
              "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
              "occupancy": "OWNER"
            }""";

    static final String INVITATION_RESPONSE = """
            {
              "id": "b7e6d5c4-3a2b-4c1d-9e8f-7a6b5c4d3e2f",
              "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
              "occupancy": "OWNER",
              "status": "PENDING",
              "createdAt": "2026-11-28T15:30:00Z",
              "expiresAt": "2026-12-05T15:30:00Z",
              "token": "3q2-7wE5vL0nYk9sXc4R1aB8dF6gH2jK5mN7pQ9rS1t",
              "invitationUrl": "http://localhost:4200/invitacion#token=3q2-7wE5vL0nYk9sXc4R1aB8dF6gH2jK5mN7pQ9rS1t"
            }""";

    static final String ACCEPT_INVITATION_REQUEST = """
            {
              "token": "3q2-7wE5vL0nYk9sXc4R1aB8dF6gH2jK5mN7pQ9rS1t"
            }""";

    static final String ACCEPTED_INVITATION_RESPONSE = """
            {
              "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
              "occupancy": "OWNER",
              "joinedAt": "2026-11-29T10:00:00Z"
            }""";

    static final String NOT_RESIDENT_ERROR = """
            {
              "type": "about:blank",
              "title": "Forbidden",
              "status": 403,
              "detail": "This action is only for residents",
              "instance": "/api/v1/invitations/accept"
            }""";

    static final String INVITATION_NOT_FOUND_ERROR = """
            {
              "type": "about:blank",
              "title": "Not Found",
              "status": 404,
              "detail": "Invitation not found",
              "instance": "/api/v1/invitations/accept"
            }""";

    static final String INVITATION_USED_ERROR = """
            {
              "type": "about:blank",
              "title": "Conflict",
              "status": 409,
              "detail": "The invitation has already been used",
              "instance": "/api/v1/invitations/accept"
            }""";

    static final String ALREADY_RESIDENT_ERROR = """
            {
              "type": "about:blank",
              "title": "Conflict",
              "status": 409,
              "detail": "The user is already a resident of building 7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
              "instance": "/api/v1/invitations/accept"
            }""";

    static final String INVITATION_EXPIRED_ERROR = """
            {
              "type": "about:blank",
              "title": "Gone",
              "status": 410,
              "detail": "The invitation has expired",
              "instance": "/api/v1/invitations/accept"
            }""";

    static final String NOT_BUILDING_ADMINISTRATOR_ERROR = """
            {
              "type": "about:blank",
              "title": "Forbidden",
              "status": 403,
              "detail": "Only the administrator of building 7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d can manage its invitations",
              "instance": "/api/v1/invitations"
            }""";

    static final String INVITATION_VALIDATION_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Invalid request content.",
              "instance": "/api/v1/invitations",
              "errors": {
                "buildingId": "must not be null",
                "occupancy": "must not be null"
              }
            }""";

    static final String INVITATION_BUILDING_NOT_FOUND_ERROR = """
            {
              "type": "about:blank",
              "title": "Not Found",
              "status": 404,
              "detail": "Building 7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d was not found",
              "instance": "/api/v1/invitations"
            }""";

    static final String INVITATION_LIST_RESPONSE = """
            [
              {
                "id": "b7e6d5c4-3a2b-4c1d-9e8f-7a6b5c4d3e2f",
                "buildingId": "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d",
                "occupancy": "OWNER",
                "status": "PENDING",
                "createdAt": "2026-11-28T15:30:00Z",
                "expiresAt": "2026-12-05T15:30:00Z",
                "usedAt": null
              }
            ]""";

    static final String INVITATION_MISSING_BUILDING_ID_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Required parameter 'buildingId' is not present.",
              "instance": "/api/v1/invitations"
            }""";

    static final String INVITATION_INVALID_BUILDING_ID_ERROR = """
            {
              "type": "about:blank",
              "title": "Bad Request",
              "status": 400,
              "detail": "Failed to convert 'buildingId' with value: 'not-a-uuid'",
              "instance": "/api/v1/invitations"
            }""";

    private OpenApiExamples() {
    }
}
