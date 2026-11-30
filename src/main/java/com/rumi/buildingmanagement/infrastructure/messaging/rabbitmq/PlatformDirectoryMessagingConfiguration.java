package com.rumi.buildingmanagement.infrastructure.messaging.rabbitmq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Queues of Building on the exchanges of IAM and Billing (T10b), for the local projections of users and subscriptions.
 * The exchanges are declared here too, with the same parameters as in their services (topic, durable), so the
 * services can start in any order. A message that cannot be applied goes to the dead letter queue.
 */
@Configuration
public class PlatformDirectoryMessagingConfiguration {

    public static final String IAM_EXCHANGE = "rumi.iam.events";
    public static final String USER_PROFILE_CHANGED_ROUTING_KEY = "iam.user-profile.changed";
    public static final String USER_PROFILE_CHANGED_QUEUE = "rumi.building-management.user-profile-changed";
    public static final String USER_PROFILE_CHANGED_DLQ = USER_PROFILE_CHANGED_QUEUE + ".dlq";

    public static final String BILLING_EXCHANGE = "rumi.billing.events";
    public static final String SUBSCRIPTION_CHANGED_ROUTING_KEY = "billing.subscription.changed";
    public static final String SUBSCRIPTION_CHANGED_QUEUE = "rumi.building-management.subscription-changed";
    public static final String SUBSCRIPTION_CHANGED_DLQ = SUBSCRIPTION_CHANGED_QUEUE + ".dlq";

    @Bean
    public TopicExchange iamEventsExchange() {
        return new TopicExchange(IAM_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange billingEventsExchange() {
        return new TopicExchange(BILLING_EXCHANGE, true, false);
    }

    @Bean
    public Queue userProfileChangedQueue() {
        return QueueBuilder.durable(USER_PROFILE_CHANGED_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(USER_PROFILE_CHANGED_DLQ)
                .build();
    }

    @Bean
    public Queue userProfileChangedDeadLetterQueue() {
        return QueueBuilder.durable(USER_PROFILE_CHANGED_DLQ).build();
    }

    @Bean
    public Binding userProfileChangedBinding(Queue userProfileChangedQueue, TopicExchange iamEventsExchange) {
        return BindingBuilder.bind(userProfileChangedQueue).to(iamEventsExchange).with(USER_PROFILE_CHANGED_ROUTING_KEY);
    }

    @Bean
    public Queue subscriptionChangedQueue() {
        return QueueBuilder.durable(SUBSCRIPTION_CHANGED_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(SUBSCRIPTION_CHANGED_DLQ)
                .build();
    }

    @Bean
    public Queue subscriptionChangedDeadLetterQueue() {
        return QueueBuilder.durable(SUBSCRIPTION_CHANGED_DLQ).build();
    }

    @Bean
    public Binding subscriptionChangedBinding(Queue subscriptionChangedQueue, TopicExchange billingEventsExchange) {
        return BindingBuilder.bind(subscriptionChangedQueue).to(billingEventsExchange)
                .with(SUBSCRIPTION_CHANGED_ROUTING_KEY);
    }
}
