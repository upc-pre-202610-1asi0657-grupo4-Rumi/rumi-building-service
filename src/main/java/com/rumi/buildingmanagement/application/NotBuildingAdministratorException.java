package com.rumi.buildingmanagement.application;

import java.util.UUID;

/**
 * The signed-in administrator does not administer the building.
 */
public class NotBuildingAdministratorException extends RuntimeException {

    public NotBuildingAdministratorException(UUID buildingId) {
        super("Only the administrator of building " + buildingId + " can manage its invitations");
    }
}
