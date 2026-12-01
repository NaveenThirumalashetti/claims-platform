package com.chubb.claims.claims_service;

import com.chubb.claims.claims_service.api.SubmitClaimRequest;
import com.chubb.claims.claims_service.domain.Claim;
import com.chubb.claims.claims_service.domain.ClaimType;
import com.chubb.claims.claims_service.event.ClaimEvent;
import com.chubb.claims.claims_service.notification.NotificationListener;
import com.chubb.claims.claims_service.notification.NotificationRepository;
import com.chubb.claims.claims_service.service.ClaimService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NotificationIdempotencyTest {

    @Autowired ClaimService claimService;
    @Autowired NotificationListener listener;
    @Autowired NotificationRepository notifications;

    @Test
    void deliveringTheSameEventTwiceCreatesOneNotification() {
        var request = new SubmitClaimRequest("SG", ClaimType.MOTOR, "POL-IDEMP",
                LocalDate.now(), "Idempotency test", new BigDecimal("100.00"), "SGD");
        Claim claim = claimService.submit(request, "claimant-1");

        ClaimEvent event = ClaimEvent.submitted(claim);
        listener.on(event);
        listener.on(event);      // redelivery, as an at-least-once consumer would see

        long rows = notifications.findAll().stream()
                .filter(n -> n.getEventId().equals(event.eventId())).count();
        assertEquals(1, rows);
    }
}