package com.chubb.claims.claims_service.api;

import com.chubb.claims.claims_service.domain.ClaimStatus;
import com.chubb.claims.claims_service.domain.ClaimStatusHistory;
import java.time.Instant;

public record ClaimHistoryEntry(ClaimStatus fromStatus, ClaimStatus toStatus, String changedBy,
                                String reason, Instant changedAt) {
    public static ClaimHistoryEntry from(ClaimStatusHistory h) {
        return new ClaimHistoryEntry(h.getFromStatus(), h.getToStatus(), h.getChangedBy(),
                h.getReason(), h.getChangedAt());
    }
}