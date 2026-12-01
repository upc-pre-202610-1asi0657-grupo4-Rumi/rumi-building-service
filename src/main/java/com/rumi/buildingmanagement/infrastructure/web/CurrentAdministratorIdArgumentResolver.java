package com.rumi.buildingmanagement.infrastructure.web;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.UUID;

/**
 * Resolves the parameters annotated with {@link CurrentAdministratorId}.
 */
public class CurrentAdministratorIdArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentAdministratorId.class)
                && UUID.class.equals(parameter.getParameterType());
    }

    @Override
    public UUID resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        UUID userId = GatewayUserIds.parse(webRequest.getHeader(CurrentAdministratorId.USER_ID_HEADER));
        if (!CurrentAdministratorId.ADMINISTRATOR.equals(webRequest.getHeader(CurrentAdministratorId.ROLE_HEADER))) {
            throw new NotAdministratorException();
        }
        return userId;
    }
}
