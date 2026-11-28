package com.rumi.buildingmanagement.infrastructure.web;

/**
 * The X-Role header set by the API gateway is not ADMINISTRATOR.
 */
public class NotAdministratorException extends RuntimeException {

    public NotAdministratorException() {
        super("Only an administrator can register a building");
    }
}
