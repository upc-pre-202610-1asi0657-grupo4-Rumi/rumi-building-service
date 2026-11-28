package com.rumi.buildingmanagement.infrastructure.web;

/**
 * The X-Role header set by the API gateway is not RESIDENT.
 */
public class NotResidentException extends RuntimeException {

    public NotResidentException() {
        super("This action is only for residents");
    }
}
