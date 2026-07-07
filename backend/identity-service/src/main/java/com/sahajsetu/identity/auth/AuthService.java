package com.sahajsetu.identity.auth;

import com.sahajsetu.identity.auth.dto.AuthResponse;
import com.sahajsetu.identity.auth.dto.LoginRequest;
import com.sahajsetu.identity.auth.dto.RegisterRequest;
import com.sahajsetu.identity.citizen.Citizen;
import com.sahajsetu.identity.citizen.CitizenRepository;
import com.sahajsetu.identity.profile.ProfileService;
import com.sahajsetu.identity.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final CitizenRepository citizenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ProfileService profileService;

    public AuthService(CitizenRepository citizenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       ProfileService profileService) {
        this.citizenRepository = citizenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.profileService = profileService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (citizenRepository.existsByEmail(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        Citizen citizen = new Citizen(
                request.email(),
                passwordEncoder.encode(request.password()),
                request.fullName());
        citizen = citizenRepository.save(citizen);

        // Seed the profile with the name they registered with (source: manual, unverified).
        // Document extraction will later confirm or correct it with higher-trust data.
        profileService.upsertManualField(citizen.getId(), "name", request.fullName());

        return new AuthResponse(jwtService.generateToken(citizen.getId(), citizen.getEmail()),
                citizen.getId(), citizen.getFullName());
    }

    public AuthResponse login(LoginRequest request) {
        Citizen citizen = citizenRepository.findByEmail(request.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), citizen.getPasswordHash())) {
            // Same message for wrong email and wrong password — don't leak which one it was.
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        return new AuthResponse(jwtService.generateToken(citizen.getId(), citizen.getEmail()),
                citizen.getId(), citizen.getFullName());
    }
}
