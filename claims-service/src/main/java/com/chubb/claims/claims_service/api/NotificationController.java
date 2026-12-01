package com.chubb.claims.claims_service.api;

import com.chubb.claims.claims_service.notification.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    public record NotificationView(UUID id, UUID claimId, String type, String message, Instant createdAt) {}

    private final NotificationService service;

    public NotificationController(NotificationService service) { this.service = service; }

    @GetMapping("/mine")
    public List<NotificationView> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.forRecipient(jwt.getSubject()).stream()
                .map(n -> new NotificationView(n.getId(), n.getClaimId(), n.getEventType(),
                        n.getMessage(), n.getCreatedAt()))
                .toList();
    }
}