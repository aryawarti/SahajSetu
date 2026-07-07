package com.sahajsetu.identity.profile.dto;

import com.sahajsetu.identity.profile.ProfileField;
import com.sahajsetu.identity.profile.ProfileService;

public record ProfileFieldDto(
        String key,
        String value,
        String source,
        double confidence,
        boolean verified,
        boolean needsConfirmation
) {
    public static ProfileFieldDto from(ProfileField field) {
        boolean needsConfirmation = !field.isVerified()
                && field.getConfidence() < ProfileService.CONFIRMATION_THRESHOLD;
        return new ProfileFieldDto(
                field.getFieldKey(),
                field.getValue(),
                field.getSource().name(),
                field.getConfidence(),
                field.isVerified(),
                needsConfirmation);
    }
}
