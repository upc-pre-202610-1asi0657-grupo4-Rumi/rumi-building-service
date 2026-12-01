package com.rumi.buildingmanagement.infrastructure.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects the id of the signed-in administrator from the headers that rumi-api-gateway sets after validating the
 * JWT. A missing or malformed X-User-Id gives 401 and an X-Role other than ADMINISTRATOR gives 403 (defense in
 * depth: the gateway already restricts these routes to administrators).
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentAdministratorId {

    String USER_ID_HEADER = "X-User-Id";
    String ROLE_HEADER = "X-Role";
    String ADMINISTRATOR = "ADMINISTRATOR";
}
