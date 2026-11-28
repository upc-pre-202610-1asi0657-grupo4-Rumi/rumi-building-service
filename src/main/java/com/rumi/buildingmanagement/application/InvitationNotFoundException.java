package com.rumi.buildingmanagement.application;

/**
 * No invitation has that token. The token is not repeated in the message.
 */
public class InvitationNotFoundException extends ResourceNotFoundException {

    public InvitationNotFoundException() {
        super("Invitation not found");
    }
}
