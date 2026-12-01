package com.rumi.buildingmanagement.infrastructure.web;

import com.rumi.buildingmanagement.application.BuildingApplicationService;
import com.rumi.buildingmanagement.domain.model.Building;
import com.rumi.buildingmanagement.infrastructure.web.dto.BuildingResidentSummaryDto;
import com.rumi.buildingmanagement.infrastructure.web.dto.BuildingRequestDto;
import com.rumi.buildingmanagement.infrastructure.web.dto.BuildingResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/buildings")
@Tag(name = "Buildings", description = "Registration and management of monitored buildings")
public class BuildingController {

    private final BuildingApplicationService buildingService;
    private final BuildingDtoMapper mapper;

    public BuildingController(BuildingApplicationService buildingService, BuildingDtoMapper mapper) {
        this.buildingService = buildingService;
        this.mapper = mapper;
    }

    @Operation(
            summary = "Register a building",
            description = "Registers a new building to be monitored (US04). "
                    + "The service generates the building id and sets the status to PENDING_SENSORS; "
                    + "the building becomes ACTIVE when its first sensor is activated. "
                    + "The administrator is the signed-in user (X-User-Id set by the gateway from the token). "
                    + "IAM then adds the building to the administrator; call POST /api/v1/users/me/token to get "
                    + "a token whose buildingIds include it."
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            description = "Data of the building to register",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BuildingRequestDto.class),
                    examples = @ExampleObject(name = "Residential tower", value = OpenApiExamples.BUILDING_REQUEST)
            )
    )
    @ApiResponse(
            responseCode = "201",
            description = "Building registered",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BuildingResponseDto.class),
                    examples = @ExampleObject(name = "Registered building", value = OpenApiExamples.BUILDING_RESPONSE)
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "A field is missing, blank or out of range, or the body is not valid JSON",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = {
                            @ExampleObject(name = "Invalid fields", value = OpenApiExamples.BUILDING_VALIDATION_ERROR),
                            @ExampleObject(name = "Malformed body", value = OpenApiExamples.BUILDING_MALFORMED_BODY)
                    }
            )
    )
    @ApiResponse(
            responseCode = "401",
            description = "X-User-Id is missing or is not a user id: the request did not go through the gateway",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(name = "No user", value = OpenApiExamples.MISSING_USER_ID_ERROR)
            )
    )
    @ApiResponse(
            responseCode = "403",
            description = "The signed-in user is not an ADMINISTRATOR",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(name = "Resident", value = OpenApiExamples.NOT_ADMINISTRATOR_ERROR)
            )
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BuildingResponseDto registerBuilding(
            @Valid @RequestBody BuildingRequestDto request,
            @Parameter(hidden = true) @CurrentAdministratorId UUID administratorUserId
    ) {
        Building building = mapper.toDomain(UUID.randomUUID(), request, administratorUserId);
        Building savedBuilding = buildingService.registerBuilding(building);
        return mapper.toResponse(savedBuilding);
    }

    @Operation(
            summary = "List buildings",
            description = "Returns the registered buildings ordered by name (US04). "
                    + "When administratorUserId is sent, only the buildings of that administrator are returned. "
                    + "The list is empty when nothing matches."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Buildings found (possibly none)",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    array = @ArraySchema(schema = @Schema(implementation = BuildingResponseDto.class)),
                    examples = @ExampleObject(name = "One building", value = OpenApiExamples.BUILDING_LIST_RESPONSE)
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "administratorUserId is not a valid UUID",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(
                            name = "Invalid administrator id",
                            value = OpenApiExamples.INVALID_ADMINISTRATOR_ID_ERROR
                    )
            )
    )
    @GetMapping
    public List<BuildingResponseDto> listBuildings(
            @Parameter(hidden = true) @CurrentGatewayUser GatewayUser user,
            @Parameter(
                    description = "Returns only the buildings registered by this administrator user, among the "
                            + "buildings of the token",
                    example = "c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f"
            )
            @RequestParam(required = false) UUID administratorUserId
    ) {
        user.requireBuildingRole();
        return buildingService.listBuildings(administratorUserId).stream()
                .filter(building -> user.isMemberOf(building.getId()))
                .map(mapper::toResponse)
                .toList();
    }

    @Operation(summary = "List the residents of a building",
            description = "Returns resident ids, occupancy and join time, oldest first. Only the administrator of the "
                    + "building can read this list; the API gateway also restricts this route to ADMINISTRATOR.")
    @ApiResponse(responseCode = "200", description = "Residents found (possibly none)",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    array = @ArraySchema(schema = @Schema(implementation = BuildingResidentSummaryDto.class))))
    @ApiResponse(responseCode = "403", description = "The signed-in administrator does not administer this building")
    @ApiResponse(responseCode = "404", description = "No building has that identifier")
    @GetMapping("/{buildingId}/residents")
    public List<BuildingResidentSummaryDto> listResidents(
            @Parameter(hidden = true) @CurrentAdministratorId UUID administratorUserId,
            @Parameter(description = "Identifier of the building") @PathVariable UUID buildingId
    ) {
        return buildingService.listResidents(administratorUserId, buildingId).stream()
                .map(BuildingResidentSummaryDto::from)
                .toList();
    }

    @Operation(
            summary = "Get a building",
            description = "Returns one building by its identifier, including its current status (US04)."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Building found",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = BuildingResponseDto.class),
                    examples = @ExampleObject(name = "Building", value = OpenApiExamples.BUILDING_RESPONSE)
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "buildingId is not a valid UUID",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(
                            name = "Invalid building id",
                            value = OpenApiExamples.INVALID_BUILDING_ID_ERROR
                    )
            )
    )
    @ApiResponse(
            responseCode = "404",
            description = "No building has that identifier",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(
                            name = "Unknown building",
                            value = OpenApiExamples.BUILDING_NOT_FOUND_ERROR
                    )
            )
    )
    @GetMapping("/{buildingId}")
    public BuildingResponseDto getBuilding(
            @Parameter(hidden = true) @CurrentGatewayUser GatewayUser user,
            @Parameter(description = "Identifier of the building",
                    example = "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d")
            @PathVariable UUID buildingId
    ) {
        user.requireMemberOf(buildingId);
        return mapper.toResponse(buildingService.getBuilding(buildingId));
    }
}
