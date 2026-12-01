package com.chubb.claims.claims_service.notification;

import com.chubb.claims.claims_service.event.ClaimEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final NotificationRepository notifications;

    public NotificationListener(NotificationRepository notifications) { this.notifications = notifications; }

    /**
     * Runs only after the claim's transaction has committed, so a rolled-back change never notifies anyone.
     * Idempotent: the same event id is processed at most once, which is what a Kafka consumer would also need.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(ClaimEvent event) {
        if (notifications.existsByEventId(event.eventId())) {
            log.info("Skipping duplicate event {}", event.eventId());
            return;
        }
        String message = switch (event) {
            case ClaimEvent.Submitted e -> "We received your claim " + e.claimNumber() + ".";
            case ClaimEvent.Assigned e -> "Your claim " + e.claimNumber() + " is now being reviewed by our claims team.";
            case ClaimEvent.InfoRequested e -> "We need more information on claim " + e.claimNumber() + ": " + e.question();
            case ClaimEvent.Decided e -> switch (e.decision()) {
                case REJECTED -> "Your claim " + e.claimNumber() + " was rejected: " + e.reason();
                default -> "Your claim " + e.claimNumber() + " was approved.";
            };
            case ClaimEvent.Settled e -> "Your claim " + e.claimNumber() + " has been settled.";
        };
        notifications.save(Notification.of(event.eventId(), event.claimId(),
                event.getClass().getSimpleName(), event.claimantId(), message));
    }
}