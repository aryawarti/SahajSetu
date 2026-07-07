package com.sahajsetu.eligibility.engine;

import com.sahajsetu.eligibility.engine.dto.VerdictResponse;
import com.sahajsetu.eligibility.i18n.LanguageResolver;
import com.sahajsetu.eligibility.journey.ChecklistService;
import com.sahajsetu.eligibility.journey.FormPrefillService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class EligibilityController {

    private final EligibilityService eligibilityService;
    private final ChecklistService checklistService;
    private final FormPrefillService formPrefillService;
    private final LanguageResolver languageResolver;

    public EligibilityController(EligibilityService eligibilityService,
                                 ChecklistService checklistService,
                                 FormPrefillService formPrefillService,
                                 LanguageResolver languageResolver) {
        this.eligibilityService = eligibilityService;
        this.checklistService = checklistService;
        this.formPrefillService = formPrefillService;
        this.languageResolver = languageResolver;
    }

    /** Discovery: every configured service ranked for this citizen (best matches first). */
    @GetMapping("/eligibility/matches")
    public List<VerdictResponse> matches(@AuthenticationPrincipal UUID citizenId,
                                         @RequestHeader(value = LanguageResolver.HEADER, required = false) String langHeader) {
        return eligibilityService.matchAll(citizenId, languageResolver.resolve(langHeader));
    }

    /** One service, with the grounded plain-language explanation. */
    @GetMapping("/eligibility/{serviceId}")
    public VerdictResponse check(@AuthenticationPrincipal UUID citizenId,
                                 @PathVariable String serviceId,
                                 @RequestHeader(value = LanguageResolver.HEADER, required = false) String langHeader) {
        return eligibilityService.checkOne(citizenId, serviceId, languageResolver.resolve(langHeader));
    }

    /** Personalized checklist: required documents vs what's already in the vault. */
    @GetMapping("/eligibility/{serviceId}/checklist")
    public ChecklistService.Checklist checklist(@AuthenticationPrincipal UUID citizenId,
                                                @PathVariable String serviceId,
                                                @RequestHeader(value = LanguageResolver.HEADER, required = false) String langHeader) {
        return checklistService.build(citizenId, serviceId, languageResolver.resolve(langHeader));
    }

    /** Application form pre-filled from the profile; the citizen reviews and submits themselves. */
    @GetMapping("/eligibility/{serviceId}/form")
    public FormPrefillService.PrefilledForm form(@AuthenticationPrincipal UUID citizenId,
                                                 @PathVariable String serviceId,
                                                 @RequestHeader(value = LanguageResolver.HEADER, required = false) String langHeader) {
        return formPrefillService.build(citizenId, serviceId, languageResolver.resolve(langHeader));
    }
}
