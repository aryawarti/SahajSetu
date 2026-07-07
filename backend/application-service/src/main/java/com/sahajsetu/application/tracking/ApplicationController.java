package com.sahajsetu.application.tracking;

import com.sahajsetu.application.config.ServiceConfigStore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/applications")
public class ApplicationController {

    private final ApplicationTrackingService tracking;
    private final ServiceConfigStore configStore;

    public ApplicationController(ApplicationTrackingService tracking, ServiceConfigStore configStore) {
        this.tracking = tracking;
        this.configStore = configStore;
    }

    // ---------- DTOs ----------

    public record StartRequest(@NotBlank String serviceId) {}

    public record StatusRequest(@NotBlank String status) {}

    public record FormRequest(String formDataJson) {}

    public record ApplicationDto(
            UUID id, String serviceId, String serviceName, String status,
            LocalDate deadline, Long daysToDeadline,
            boolean checklistComplete, String blockedByServiceId, String blockedByServiceName,
            List<ApplicationTrackingService.ChecklistView.Item> checklist,
            String formDataJson, Instant createdAt, Instant updatedAt) {}

    public record TimelineEntry(String fromStatus, String toStatus, Instant at) {}

    // ---------- endpoints ----------

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationDto start(@AuthenticationPrincipal UUID citizenId,
                                @Valid @RequestBody StartRequest request,
                                @RequestHeader(value = "X-Language", required = false) String lang) {
        return toDto(tracking.start(citizenId, request.serviceId()), lang);
    }

    @GetMapping("/me")
    public List<ApplicationDto> mine(@AuthenticationPrincipal UUID citizenId,
                                     @RequestHeader(value = "X-Language", required = false) String lang) {
        return tracking.myApplications(citizenId).stream()
                .map(a -> toDto(a, lang))
                .toList();
    }

    @GetMapping("/{id}")
    public ApplicationDto one(@AuthenticationPrincipal UUID citizenId,
                              @PathVariable UUID id,
                              @RequestHeader(value = "X-Language", required = false) String lang) {
        return toDto(tracking.getOwned(citizenId, id), lang);
    }

    @GetMapping("/{id}/timeline")
    public List<TimelineEntry> timeline(@AuthenticationPrincipal UUID citizenId, @PathVariable UUID id) {
        return tracking.timeline(citizenId, id).stream()
                .map(h -> new TimelineEntry(h.getFromStatus(), h.getToStatus(), h.getAt()))
                .toList();
    }

    @PatchMapping("/{id}/status")
    public ApplicationDto updateStatus(@AuthenticationPrincipal UUID citizenId,
                                       @PathVariable UUID id,
                                       @Valid @RequestBody StatusRequest request,
                                       @RequestHeader(value = "X-Language", required = false) String lang) {
        Application.Status target = Application.Status.valueOf(request.status().toUpperCase());
        return toDto(tracking.updateStatus(citizenId, id, target), lang);
    }

    @PutMapping("/{id}/form")
    public ApplicationDto saveForm(@AuthenticationPrincipal UUID citizenId,
                                   @PathVariable UUID id,
                                   @RequestBody FormRequest request,
                                   @RequestHeader(value = "X-Language", required = false) String lang) {
        return toDto(tracking.saveForm(citizenId, id, request.formDataJson()), lang);
    }

    // ---------- mapping ----------

    private ApplicationDto toDto(Application application, String langHeader) {
        String lang = "hi".equalsIgnoreCase(langHeader == null ? "" : langHeader.trim()) ? "hi" : "en";
        var checklist = tracking.checklist(application);

        String blockedByName = checklist.blockedByServiceId() == null ? null
                : configStore.get(checklist.blockedByServiceId()).name(lang);

        Long daysToDeadline = application.getDeadline() == null ? null
                : java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), application.getDeadline());

        return new ApplicationDto(
                application.getId(),
                application.getServiceId(),
                configStore.get(application.getServiceId()).name(lang),
                application.getStatus().name(),
                application.getDeadline(),
                daysToDeadline,
                checklist.complete(),
                checklist.blockedByServiceId(),
                blockedByName,
                checklist.items(),
                application.getFormDataJson(),
                application.getCreatedAt(),
                application.getUpdatedAt());
    }
}
