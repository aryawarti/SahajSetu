package com.sahajsetu.eligibility.journey;

import com.sahajsetu.eligibility.clients.ProfileClient;
import com.sahajsetu.eligibility.config.ServiceConfig;
import com.sahajsetu.eligibility.config.ServiceConfigStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pre-fills a service's application form from the citizen's profile.
 * The form schema comes from config; the values come from the profile; the citizen
 * reviews everything before using it — SahajSetu assists, it never submits (spec §5.4).
 */
@Service
public class FormPrefillService {

    public record PrefilledField(
            String key,
            String label,
            String type,
            boolean required,
            String value,          // null → citizen must fill it in
            boolean fromProfile
    ) {}

    public record PrefilledForm(
            String serviceId,
            List<PrefilledField> fields,
            List<StepDto> processSteps,
            String submissionMode,
            String submissionNote
    ) {
        public record StepDto(int step, String text) {}
    }

    private final ServiceConfigStore configStore;
    private final ProfileClient profileClient;

    public FormPrefillService(ServiceConfigStore configStore, ProfileClient profileClient) {
        this.configStore = configStore;
        this.profileClient = profileClient;
    }

    public PrefilledForm build(UUID citizenId, String serviceId, String lang) {
        ServiceConfig config = configStore.get(serviceId);
        Map<String, String> profile = profileClient.getTrustedProfile(citizenId);

        List<PrefilledField> fields = config.formSchema().stream()
                .map(f -> {
                    String value = f.profileField() == null ? null : profile.get(f.profileField());
                    return new PrefilledField(
                            f.key(),
                            lang.equals("hi") ? f.labelHi() : f.labelEn(),
                            f.type(),
                            f.required(),
                            value,
                            value != null);
                })
                .toList();

        List<PrefilledForm.StepDto> steps = config.processSteps().stream()
                .map(s -> new PrefilledForm.StepDto(s.step(),
                        lang.equals("hi") ? s.textHi() : s.textEn()))
                .toList();

        return new PrefilledForm(
                serviceId,
                fields,
                steps,
                config.submission().get(lang.equals("hi") ? "mode_hi" : "mode_en"),
                config.submission().get(lang.equals("hi") ? "note_hi" : "note_en"));
    }
}
