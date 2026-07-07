package com.sahajsetu.identity.profile;

import com.sahajsetu.identity.profile.dto.ConfirmFieldRequest;
import com.sahajsetu.identity.profile.dto.ProfileFieldDto;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Citizen-facing profile API. The citizen id always comes from the JWT
 * (@AuthenticationPrincipal), never from the URL — that's the tenant-isolation rule.
 */
@RestController
@RequestMapping("/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/me")
    public List<ProfileFieldDto> myProfile(@AuthenticationPrincipal UUID citizenId) {
        return profileService.getProfile(citizenId).stream()
                .map(ProfileFieldDto::from)
                .toList();
    }

    /** The citizen confirms (or corrects) a low-confidence extracted value. */
    @PatchMapping("/confirm-field")
    public ProfileFieldDto confirmField(@AuthenticationPrincipal UUID citizenId,
                                        @Valid @RequestBody ConfirmFieldRequest request) {
        return ProfileFieldDto.from(
                profileService.confirmField(citizenId, request.key(), request.value()));
    }

    /** Lets the citizen add/fix a field by hand (e.g. category, course name). */
    @PutMapping("/field")
    public ProfileFieldDto upsertField(@AuthenticationPrincipal UUID citizenId,
                                       @Valid @RequestBody ConfirmFieldRequest request) {
        profileService.upsertManualField(citizenId, request.key(), request.value());
        return ProfileFieldDto.from(
                profileService.getProfile(citizenId).stream()
                        .filter(f -> f.getFieldKey().equals(request.key()))
                        .findFirst()
                        .orElseThrow());
    }
}
