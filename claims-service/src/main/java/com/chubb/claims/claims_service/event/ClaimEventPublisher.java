package com.chubb.claims.claims_service.event;

/** Services depend on this interface only. Today it is in-process; a Kafka/outbox implementation can replace it. */
public interface ClaimEventPublisher {
    void publish(ClaimEvent event);
}