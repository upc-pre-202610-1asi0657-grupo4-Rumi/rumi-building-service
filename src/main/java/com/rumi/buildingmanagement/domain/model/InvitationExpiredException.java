package com.rumi.buildingmanagement.domain.model;

/**
 * The invitation can no longer be accepted; the administrator can create a new one.
 */
public class InvitationExpiredException extends RuntimeException {

    public InvitationExpiredException() {
        super("The invitation has expired");
    }
}
