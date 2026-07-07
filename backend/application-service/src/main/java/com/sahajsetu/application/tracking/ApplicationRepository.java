package com.sahajsetu.application.tracking;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    List<Application> findByCitizenIdOrderByUpdatedAtDesc(UUID citizenId);

    /** Tenant isolation: every lookup is scoped by citizenId. */
    Optional<Application> findByIdAndCitizenId(UUID id, UUID citizenId);

    Optional<Application> findByCitizenIdAndServiceId(UUID citizenId, String serviceId);

    List<Application> findByCitizenIdAndStatus(UUID citizenId, Application.Status status);

    List<Application> findByStatusInAndDeadlineIsNotNull(List<Application.Status> statuses);
}
