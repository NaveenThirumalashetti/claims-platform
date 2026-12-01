package com.chubb.claims.claims_service.notification;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @Column(name = "claim_id", nullable = false)
    private UUID claimId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(nullable = false)
    private String recipient;

    @Column(nullable = false, columnDefinition = "text")
    private String message;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Notification() {}

    public static Notification of(UUID eventId, UUID claimId, String eventType, String recipient, String message) {
        Notification n = new Notification();
        n.id = UUID.randomUUID();
        n.eventId = eventId;
        n.claimId = claimId;
        n.eventType = eventType;
        n.recipient = recipient;
        n.message = message;
        n.createdAt = Instant.now();
        return n;
    }

    public UUID getId() { return id; }
    public UUID getEventId() { return eventId; }
    public UUID getClaimId() { return claimId; }
    public String getEventType() { return eventType; }
    public String getRecipient() { return recipient; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}