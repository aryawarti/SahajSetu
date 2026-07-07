package com.sahajsetu.application.tracking;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ApplicationHistoryRepository extends JpaRepository<ApplicationHistory, UUID> {

    List<ApplicationHistory> findByApplicationIdOrderByAtAsc(UUID applicationId);
}
