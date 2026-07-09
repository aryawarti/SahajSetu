package com.sahajsetu.document.digilocker;

import com.sahajsetu.document.vault.DocumentDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * The DigiLocker lane's API.
 *
 * Real-world flow (spec §10.3): /connect returns the issuer's OAuth2 consent URL,
 * the citizen authenticates ON DIGILOCKER'S OWN PAGE (we never see the password),
 * the callback completes the fetch. The simulator collapses consent into the
 * frontend modal + /fetch, but the endpoints keep the real flow's shape.
 */
@RestController
@RequestMapping("/documents/digilocker")
public class DigiLockerController {

    private final DigiLockerService digiLockerService;

    public DigiLockerController(DigiLockerService digiLockerService) {
        this.digiLockerService = digiLockerService;
    }

    public record FetchRequest(@NotEmpty List<String> types, String citizenName) {}

    /** What can be fetched (the consent modal renders this). */
    @GetMapping("/available")
    public List<DigiLockerService.AvailableDocument> available() {
        return DigiLockerService.AVAILABLE;
    }

    /** Citizen granted consent → fetch the selected verified documents. */
    @PostMapping("/fetch")
    public List<DocumentDto> fetch(@AuthenticationPrincipal UUID citizenId,
                                   @Valid @RequestBody FetchRequest request) {
        return digiLockerService.fetch(citizenId, request.citizenName(), request.types()).stream()
                .map(DocumentDto::from)
                .toList();
    }
}
