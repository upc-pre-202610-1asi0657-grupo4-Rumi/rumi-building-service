package com.rumi.buildingmanagement.domain.service;

/**
 * Produces the single-use tokens of the invitations and the hash under which they are stored.
 */
public interface InvitationTokenGenerator {

    GeneratedInvitationToken generate();

    /** Hash of a token received from a resident, to find its invitation. */
    String hash(String token);
}
