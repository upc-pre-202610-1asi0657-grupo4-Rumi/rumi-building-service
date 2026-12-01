package com.rumi.buildingmanagement.application;

import java.util.UUID;

/**
 * The resident already belongs to the building through another invitation; this one stays unused.
 */
public class AlreadyResidentException extends RuntimeException {

    public AlreadyResidentException(UUID buildingId) {
        super("The user is already a resident of building " + buildingId);
    }
}
