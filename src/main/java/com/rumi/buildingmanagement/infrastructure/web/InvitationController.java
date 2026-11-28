package com.rumi.buildingmanagement.infrastructure.web;

import com.rumi.buildingmanagement.application.BuildingApplicationService;
import com.rumi.buildingmanagement.infrastructure.web.dto.CreatedInvitationResponseDto;
import com.rumi.buildingmanagement.infrastructure.web.dto.InvitationRequestDto;
import com.rumi.buildingmanagement.infrastructure.web.dto.InvitationResponseDto;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/invitations")
@Tag(name = "Invitations", description = "Invitation codes that let residents join a building")
public class InvitationController {

    private final BuildingApplicationService buildingService;
    private final InvitationDtoMapper mapper;

    public InvitationController(BuildingApplicationService buildingService, InvitationDtoMapper mapper) {
        this.buildingService = buildingService;
        this.mapper = mapper;
    }

    @Operation(
            summary = "Invite a resident to a building",
            description = "Creates an invitation of the building's administrator for an OWNER or a TENANT (US06). "
                    + "Only the administrator of the building can invite (X-User-Id set by the gateway). The response "
                    + "carries a single-use token and an invitationUrl (token in the fragment, #token=) that the "
                    + "administrator shares, for example by WhatsApp; the token is stored only as a hash and is not "
                    + "shown again. The invitation expires after 7 days."
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            required = true,
            description = "Building the resident is invited to",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = InvitationRequestDto.class),
                    examples = @ExampleObject(name = "Invitation", value = OpenApiExamples.INVITATION_REQUEST)
            )
    )
    @ApiResponse(
            responseCode = "201",
            description = "Invitation created",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = CreatedInvitationResponseDto.class),
                    examples = @ExampleObject(
                            name = "Pending invitation with its token",
                            value = OpenApiExamples.INVITATION_RESPONSE
                    )
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "buildingId or occupancy is missing or invalid",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(
                            name = "Missing fields",
                            value = OpenApiExamples.INVITATION_VALIDATION_ERROR
                    )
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
            description = "The signed-in user is not an ADMINISTRATOR, or does not administer this building",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(name = "Another building",
                            value = OpenApiExamples.NOT_BUILDING_ADMINISTRATOR_ERROR)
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
                            value = OpenApiExamples.INVITATION_BUILDING_NOT_FOUND_ERROR
                    )
            )
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedInvitationResponseDto inviteResident(
            @Valid @RequestBody InvitationRequestDto request,
            @Parameter(hidden = true) @CurrentAdministratorId UUID administratorId
    ) {
        return mapper.toCreatedResponse(
                buildingService.inviteResident(administratorId, request.buildingId(), request.occupancy()));
    }

    @Operation(
            summary = "List the invitations of a building",
            description = "Returns the invitations of the building, newest first, to its administrator (US06). "
                    + "The tokens are never listed. The list is empty when the building has no invitations yet."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Invitations of the building (possibly none)",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    array = @ArraySchema(schema = @Schema(implementation = InvitationResponseDto.class)),
                    examples = @ExampleObject(
                            name = "One invitation",
                            value = OpenApiExamples.INVITATION_LIST_RESPONSE
                    )
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "buildingId is missing or is not a valid UUID",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = {
                            @ExampleObject(
                                    name = "Missing building id",
                                    value = OpenApiExamples.INVITATION_MISSING_BUILDING_ID_ERROR
                            ),
                            @ExampleObject(
                                    name = "Invalid building id",
                                    value = OpenApiExamples.INVITATION_INVALID_BUILDING_ID_ERROR
                            )
                    }
            )
    )
    @ApiResponse(
            responseCode = "401",
            description = "X-User-Id is missing or is not a user id",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(name = "No user", value = OpenApiExamples.MISSING_USER_ID_ERROR)
            )
    )
    @ApiResponse(
            responseCode = "403",
            description = "The signed-in user is not the administrator of this building",
            content = @Content(
                    mediaType = OpenApiExamples.PROBLEM_JSON,
                    schema = @Schema(implementation = ProblemDetail.class),
                    examples = @ExampleObject(name = "Another building",
                            value = OpenApiExamples.NOT_BUILDING_ADMINISTRATOR_ERROR)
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
                            value = OpenApiExamples.INVITATION_BUILDING_NOT_FOUND_ERROR
                    )
            )
    )
    @GetMapping
    public List<InvitationResponseDto> listInvitations(
            @Parameter(
                    description = "Identifier of the building whose invitations are listed",
                    required = true,
                    example = "7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d"
            )
            @RequestParam UUID buildingId,
            @Parameter(hidden = true) @CurrentAdministratorId UUID administratorId
    ) {
        return buildingService.listInvitations(administratorId, buildingId).stream()
                .map(mapper::toResponse)
                .toList();
    }
}
