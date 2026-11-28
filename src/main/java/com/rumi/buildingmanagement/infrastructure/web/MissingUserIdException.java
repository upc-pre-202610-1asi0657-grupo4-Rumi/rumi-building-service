package com.rumi.buildingmanagement.infrastructure.web;

/**
 * The X-User-Id header set by the API gateway is missing or is not a user id.
 */
public class MissingUserIdException extends RuntimeException {

    public MissingUserIdException() {
        super("The request has no valid X-User-Id header from the API gateway");
    }
}
