package com.sahajsetu.identity.internal;

import com.sahajsetu.identity.profile.ProfileService;
import com.sahajsetu.identity.profile.dto.ExtractedFieldDto;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service-to-service endpoints (guarded by InternalTokenFilter, not citizen JWTs).
 *
 *  - eligibility-service reads the trusted profile values to evaluate rules against.
 *  - document-service pushes fields it extracted from a processed document.
 *    // PHASE-2: the push becomes a Kafka `document.processed` event this service consumes.
 */
@RestController
@RequestMapping("/internal/profiles")
public class InternalProfileController {

    private final ProfileService profileService;

    public InternalProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/{citizenId}")
    public Map<String, String> getTrustedProfile(@PathVariable UUID citizenId) {
        return profileService.getTrustedProfileValues(citizenId);
    }

    @PostMapping("/{citizenId}/merge")
    public void mergeExtractedFields(@PathVariable UUID citizenId,
                                     @RequestBody List<ExtractedFieldDto> fields) {
        profileService.mergeExtractedFields(citizenId, fields);
    }
}
