package com.sahajsetu.identity.auth.dto;

import java.util.UUID;

public record AuthResponse(String token, UUID citizenId, String fullName) {}
