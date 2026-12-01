package com.chubb.claims.claims_service.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    boolean existsByEventId(UUID eventId);
    List<Notification> findByRecipientOrderByCreatedAtDesc(String recipient);
}