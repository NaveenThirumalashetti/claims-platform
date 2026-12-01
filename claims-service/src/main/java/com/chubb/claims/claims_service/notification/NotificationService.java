package com.chubb.claims.claims_service.notification;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) { this.notifications = notifications; }

    @Transactional(readOnly = true)
    public List<Notification> forRecipient(String userId) {
        return notifications.findByRecipientOrderByCreatedAtDesc(userId);
    }
}