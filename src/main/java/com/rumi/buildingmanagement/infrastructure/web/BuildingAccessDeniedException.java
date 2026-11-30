package com.rumi.buildingmanagement.infrastructure.web;

import java.util.UUID;

/**
 * The signed-in user may not do this in the building (403): the building is not in its token, its role is not a
 * building role, or the action is for the administrator.
 */
public class BuildingAccessDeniedException extends RuntimeException {

    private BuildingAccessDeniedException(String message) {
        super(message);
    }

    static BuildingAccessDeniedException forBuilding(UUID buildingId) {
        return new BuildingAccessDeniedException("You do not belong to building " + buildingId);
    }

    static BuildingAccessDeniedException forRole() {
        return new BuildingAccessDeniedException("Only administrators and residents of a building can do this");
    }

    static BuildingAccessDeniedException administratorOnly() {
        return new BuildingAccessDeniedException("Only the administrator of the building can do this");
    }
}
