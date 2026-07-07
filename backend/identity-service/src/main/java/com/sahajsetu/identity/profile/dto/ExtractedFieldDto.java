package com.sahajsetu.identity.profile.dto;

import com.sahajsetu.identity.profile.ProfileField;

/** One field extracted from a document, as sent by document-service. */
public record ExtractedFieldDto(
        String key,
        String value,
        double confidence,
        ProfileField.Source source
) {}
