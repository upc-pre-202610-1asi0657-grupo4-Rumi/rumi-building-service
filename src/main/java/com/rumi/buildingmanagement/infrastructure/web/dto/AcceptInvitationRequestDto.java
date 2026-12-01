package com.rumi.buildingmanagement.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(name = "AcceptInvitationRequest", description = "Token of the invitation, taken from the #token= fragment of its link")
public record AcceptInvitationRequestDto(
        @Schema(description = "Single-use token of the invitation", example = "3q2-7wE5vL0nYk9sXc4R1aB8dF6gH2jK5mN7pQ9rS1t",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100)
        @NotBlank
        @Size(max = 100)
        String token
) {

    /** Never prints the token. */
    @Override
    public String toString() {
        return "AcceptInvitationRequestDto[token=***]";
    }
}
