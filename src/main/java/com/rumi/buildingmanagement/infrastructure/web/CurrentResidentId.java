package com.rumi.buildingmanagement.infrastructure.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects the id of the signed-in resident from the headers that rumi-api-gateway sets after validating the JWT.
 * A missing or malformed X-User-Id gives 401 and an X-Role other than RESIDENT gives 403.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentResidentId {

    String RESIDENT = "RESIDENT";
}
