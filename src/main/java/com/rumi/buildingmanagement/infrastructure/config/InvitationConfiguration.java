package com.rumi.buildingmanagement.infrastructure.config;

import com.rumi.buildingmanagement.application.InvitationPolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(InvitationProperties.class)
public class InvitationConfiguration {

    @Bean
    public InvitationPolicy invitationPolicy(InvitationProperties properties) {
        return new InvitationPolicy(properties.ttl());
    }
}
