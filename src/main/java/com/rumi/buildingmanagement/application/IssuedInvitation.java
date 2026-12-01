package com.rumi.buildingmanagement.application;

import com.rumi.buildingmanagement.domain.model.ResidentInvitation;

/**
 * A new invitation with its token. The token is returned to the administrator once and never stored.
 */
public record IssuedInvitation(ResidentInvitation invitation, String token) {

    /** Never prints the token. */
    @Override
    public String toString() {
        return "IssuedInvitation[" + invitation + "]";
    }
}
