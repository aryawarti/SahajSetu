package com.sahajsetu.notification.feed;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationRepository repository;

    public NotificationController(NotificationRepository repository) {
        this.repository = repository;
    }

    public record NotificationDto(UUID id, String type, String message, boolean read, Instant createdAt) {}

    @GetMapping("/me")
    public List<NotificationDto> mine(@AuthenticationPrincipal UUID citizenId,
                                      @RequestHeader(value = "X-Language", required = false) String lang) {
        boolean hindi = "hi".equalsIgnoreCase(lang == null ? "" : lang.trim());
        return repository.findTop50ByCitizenIdOrderByCreatedAtDesc(citizenId).stream()
                .map(n -> new NotificationDto(n.getId(), n.getType().name(),
                        hindi ? n.getMessageHi() : n.getMessageEn(), n.isRead(), n.getCreatedAt()))
                .toList();
    }

    @GetMapping("/me/unread-count")
    public Map<String, Long> unreadCount(@AuthenticationPrincipal UUID citizenId) {
        return Map.of("unread", repository.countByCitizenIdAndReadFalse(citizenId));
    }

    @PatchMapping("/{id}/read")
    public void markRead(@AuthenticationPrincipal UUID citizenId, @PathVariable UUID id) {
        Notification notification = repository.findByIdAndCitizenId(id, citizenId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        notification.markRead();
        repository.save(notification);
    }
}
