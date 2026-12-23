package com.shutterbox.storage.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Publishes usage and lifecycle events. This adapter logs locally; the production
 * implementation writes to a Kafka topic consumed by downstream growth/notification systems.
 */
@Component
public class EventPublisher {
    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    public void publish(String topic, String key, String payload) {
        log.info("event topic={} key={} payload={}", topic, key, payload);
    }
}
