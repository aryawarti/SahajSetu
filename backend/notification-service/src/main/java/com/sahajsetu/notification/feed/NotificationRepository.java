package com.sahajsetu.notification.feed;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findTop50ByCitizenIdOrderByCreatedAtDesc(UUID citizenId);

    long countByCitizenIdAndReadFalse(UUID citizenId);

    boolean existsByEventId(UUID eventId);

    Optional<Notification> findByIdAndCitizenId(UUID id, UUID citizenId);
}
