package com.chubb.claims.claims_service.event;

import com.chubb.claims.claims_service.domain.Claim;
import com.chubb.claims.claims_service.domain.ClaimStatus;

import java.time.Instant;
import java.util.UUID;

/** Facts about something that happened to a claim. Every event has a unique id so consumers can be idempotent. */
public sealed interface ClaimEvent {

    UUID eventId();
    UUID claimId();
    String claimNumber();
    String claimantId();
    Instant occurredAt();

    record Submitted(UUID eventId, UUID claimId, String claimNumber, String claimantId, Instant occurredAt)
            implements ClaimEvent {}

    record Assigned(UUID eventId, UUID claimId, String claimNumber, String claimantId, Instant occurredAt,
                    String officerId) implements ClaimEvent {}

    record InfoRequested(UUID eventId, UUID claimId, String claimNumber, String claimantId, Instant occurredAt,
                         String question) implements ClaimEvent {}

    record Decided(UUID eventId, UUID claimId, String claimNumber, String claimantId, Instant occurredAt,
                   ClaimStatus decision, String reason) implements ClaimEvent {}

    record Settled(UUID eventId, UUID claimId, String claimNumber, String claimantId, Instant occurredAt)
            implements ClaimEvent {}

    static Submitted submitted(Claim c) {
        return new Submitted(UUID.randomUUID(), c.getId(), c.getClaimNumber(), c.getClaimantId(), Instant.now());
    }
    static Assigned assigned(Claim c, String officerId) {
        return new Assigned(UUID.randomUUID(), c.getId(), c.getClaimNumber(), c.getClaimantId(), Instant.now(), officerId);
    }
    static InfoRequested infoRequested(Claim c, String question) {
        return new InfoRequested(UUID.randomUUID(), c.getId(), c.getClaimNumber(), c.getClaimantId(), Instant.now(), question);
    }
    static Decided decided(Claim c, String reason) {
        return new Decided(UUID.randomUUID(), c.getId(), c.getClaimNumber(), c.getClaimantId(), Instant.now(), c.getStatus(), reason);
    }
    static Settled settled(Claim c) {
        return new Settled(UUID.randomUUID(), c.getId(), c.getClaimNumber(), c.getClaimantId(), Instant.now());
    }
}