package com.chubb.claims.claims_service.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClaimStatusTest {

    @Test
    void happyPathIsAllowed() {
        assertTrue(ClaimStatus.SUBMITTED.canTransitionTo(ClaimStatus.UNDER_REVIEW));
        assertTrue(ClaimStatus.UNDER_REVIEW.canTransitionTo(ClaimStatus.ASSESSED));
        assertTrue(ClaimStatus.ASSESSED.canTransitionTo(ClaimStatus.APPROVED));
        assertTrue(ClaimStatus.APPROVED.canTransitionTo(ClaimStatus.SETTLED));
    }

    @Test
    void cannotSkipStages() {
        assertFalse(ClaimStatus.SUBMITTED.canTransitionTo(ClaimStatus.APPROVED));
        assertFalse(ClaimStatus.UNDER_REVIEW.canTransitionTo(ClaimStatus.SETTLED));
    }

    @Test
    void terminalStatesHaveNoExit() {
        assertTrue(ClaimStatus.REJECTED.allowedNext().isEmpty());
        assertTrue(ClaimStatus.SETTLED.allowedNext().isEmpty());
    }

    @Test
    void entityRejectsIllegalTransition() {
        Claim c = Claim.submit("SG", ClaimType.MOTOR, "u1", "POL-1",
                java.time.LocalDate.now(), "dent", java.math.BigDecimal.TEN, "SGD");
        assertThrows(InvalidStatusTransitionException.class, () -> c.changeStatus(ClaimStatus.SETTLED));
    }

    @Test
    void rejectionIsPossibleDuringReviewAndAfterAssessment() {
        assertTrue(ClaimStatus.UNDER_REVIEW.canTransitionTo(ClaimStatus.REJECTED));
        assertTrue(ClaimStatus.ASSESSED.canTransitionTo(ClaimStatus.REJECTED));
        assertFalse(ClaimStatus.SUBMITTED.canTransitionTo(ClaimStatus.REJECTED));
        assertFalse(ClaimStatus.APPROVED.canTransitionTo(ClaimStatus.REJECTED));
    }

    @Test
    void rejectingStoresTheDecisionReason() {
        Claim c = Claim.submit("SG", ClaimType.MOTOR, "claimant-1", "POL-1",
                java.time.LocalDate.now(), "dent", java.math.BigDecimal.TEN, "SGD");
        c.pickUp("officer-1");
        c.reject("Policy had lapsed");
        assertEquals(ClaimStatus.REJECTED, c.getStatus());
        assertEquals("Policy had lapsed", c.getDecisionReason());
    }
}