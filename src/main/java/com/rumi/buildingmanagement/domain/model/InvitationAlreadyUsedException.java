package com.rumi.buildingmanagement.domain.model;

/**
 * Another user already accepted the invitation: its token works once.
 */
public class InvitationAlreadyUsedException extends RuntimeException {

    public InvitationAlreadyUsedException() {
        super("The invitation has already been used");
    }
}
