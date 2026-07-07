package com.sahajsetu.identity.profile;

import com.sahajsetu.identity.profile.dto.ExtractedFieldDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ProfileService {

    private static final Logger log = LoggerFactory.getLogger(ProfileService.class);

    /** Below this confidence an extracted value must be confirmed by the citizen. */
    public static final double CONFIRMATION_THRESHOLD = 0.8;

    private final ProfileFieldRepository repository;

    public ProfileService(ProfileFieldRepository repository) {
        this.repository = repository;
    }

    public List<ProfileField> getProfile(UUID citizenId) {
        return repository.findByCitizenId(citizenId);
    }

    /**
     * The flat "fieldKey → value" view used by the eligibility engine.
     * Only verified or high-confidence values are included — eligibility must never be
     * decided on data the citizen hasn't trusted yet (confirm-before-trust, spec §5.6).
     */
    public Map<String, String> getTrustedProfileValues(UUID citizenId) {
        return repository.findByCitizenId(citizenId).stream()
                .filter(f -> f.isVerified() || f.getConfidence() >= CONFIRMATION_THRESHOLD)
                .collect(Collectors.toMap(ProfileField::getFieldKey, ProfileField::getValue));
    }

    @Transactional
    public void upsertManualField(UUID citizenId, String key, String value) {
        // The citizen typed it themselves: full confidence, verified.
        upsert(citizenId, key, value, ProfileField.Source.MANUAL, 1.0, true);
    }

    /**
     * Merge fields extracted from a processed document into the profile.
     * Called by document-service.  // PHASE-2: becomes a Kafka `document.processed` consumer.
     *
     * Precedence rule (spec §16): DIGILOCKER > DOCUMENT > MANUAL. A lower-trust source
     * never silently overwrites a value the citizen has already verified.
     */
    @Transactional
    public void mergeExtractedFields(UUID citizenId, List<ExtractedFieldDto> fields) {
        for (ExtractedFieldDto field : fields) {
            boolean verified = field.confidence() >= CONFIRMATION_THRESHOLD
                    && field.source() == ProfileField.Source.DIGILOCKER;

            var existing = repository.findByCitizenIdAndFieldKey(citizenId, field.key());
            if (existing.isPresent() && shouldKeepExisting(existing.get(), field)) {
                log.info("Keeping existing profile field '{}' for citizen {} (higher trust)",
                        field.key(), citizenId);
                continue;
            }

            upsert(citizenId, field.key(), field.value(), field.source(), field.confidence(), verified);
        }
    }

    /** A citizen-confirmed value only yields to a strictly more trusted source. */
    private boolean shouldKeepExisting(ProfileField existing, ExtractedFieldDto incoming) {
        boolean incomingMoreTrustedSource =
                incoming.source().ordinal() > existing.getSource().ordinal();
        if (existing.isVerified()) {
            return !incomingMoreTrustedSource;
        }
        // Neither is citizen-confirmed: prefer the more trusted source, then higher confidence.
        if (incomingMoreTrustedSource) {
            return false;
        }
        return incoming.confidence() <= existing.getConfidence();
    }

    @Transactional
    public ProfileField confirmField(UUID citizenId, String key, String confirmedValue) {
        ProfileField field = repository.findByCitizenIdAndFieldKey(citizenId, key)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No profile field '" + key + "'"));
        field.confirm(confirmedValue);
        return repository.save(field);
    }

    private void upsert(UUID citizenId, String key, String value,
                        ProfileField.Source source, double confidence, boolean verified) {
        repository.findByCitizenIdAndFieldKey(citizenId, key)
                .ifPresentOrElse(
                        existing -> {
                            existing.updateValue(value, source, confidence, verified);
                            repository.save(existing);
                        },
                        () -> repository.save(new ProfileField(
                                citizenId, key, value, source, confidence, verified)));
    }
}
