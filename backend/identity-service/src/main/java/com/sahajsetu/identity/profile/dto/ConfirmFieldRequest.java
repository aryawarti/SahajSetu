package com.sahajsetu.identity.profile.dto;

import jakarta.validation.constraints.NotBlank;

public record ConfirmFieldRequest(
        @NotBlank String key,
        @NotBlank String value
) {}
