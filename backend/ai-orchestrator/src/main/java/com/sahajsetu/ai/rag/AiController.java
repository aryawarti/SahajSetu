package com.sahajsetu.ai.rag;

import com.sahajsetu.ai.intent.IntentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/ai")
public class AiController {

    private final RagService ragService;
    private final IntentService intentService;

    public AiController(RagService ragService, IntentService intentService) {
        this.ragService = ragService;
        this.intentService = intentService;
    }

    public record AskRequest(@NotBlank String question) {}

    /** Citizen-facing (JWT): the floating assistant's Q&A endpoint. */
    @PostMapping("/ask")
    public RagService.Answer ask(@Valid @RequestBody AskRequest request,
                                 @RequestHeader(value = "X-Language", required = false) String language) {
        return ragService.ask(request.question(), language == null ? "en" : language);
    }

    /** Citizen-facing (JWT): the Home search bar — free text → service / question / out-of-scope. */
    @PostMapping("/intent")
    public IntentService.IntentResult intent(@Valid @RequestBody AskRequest request,
                                             @RequestHeader(value = "X-Language", required = false) String language) {
        return intentService.classify(request.question(), language == null ? "en" : language);
    }

    /** Service-to-service (internal token): eligibility-service asks for verdict phrasing. */
    @PostMapping("/explain")
    public Map<String, String> explain(@RequestBody RagService.ExplainRequest request) {
        return Map.of("explanation", ragService.explain(request));
    }
}
