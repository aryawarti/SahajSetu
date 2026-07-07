package com.sahajsetu.identity.profile;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProfileFieldRepository extends JpaRepository<ProfileField, UUID> {

    List<ProfileField> findByCitizenId(UUID citizenId);

    Optional<ProfileField> findByCitizenIdAndFieldKey(UUID citizenId, String fieldKey);
}
