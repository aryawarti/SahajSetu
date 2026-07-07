package com.sahajsetu.application.tracking;

import com.sahajsetu.application.clients.DocumentClient;
import com.sahajsetu.application.config.ServiceConfigStore;
import com.sahajsetu.application.config.ServiceConfigStore.ServiceConfig;
import com.sahajsetu.application.events.EventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The application lifecycle logic.
 *
 * Everything here is generic over the service config — checklist items come from
 * requiredDocuments, blocking comes from issuesDocumentType, deadlines from deadline.
 * No scheme-specific code (the config-driven rule applies to the journey too).
 */
@Service
public class ApplicationTrackingService {

    private static final Logger log = LoggerFactory.getLogger(ApplicationTrackingService.class);

    private final ApplicationRepository applications;
    private final ApplicationHistoryRepository history;
    private final ServiceConfigStore configStore;
    private final DocumentClient documentClient;
    private final EventPublisher events;

    public ApplicationTrackingService(ApplicationRepository applications,
                                      ApplicationHistoryRepository history,
                                      ServiceConfigStore configStore,
                                      DocumentClient documentClient,
                                      EventPublisher events) {
        this.applications = applications;
        this.history = history;
        this.configStore = configStore;
        this.documentClient = documentClient;
        this.events = events;
    }

    // ---------- creation ----------

    @Transactional
    public Application start(UUID citizenId, String serviceId) {
        ServiceConfig config = configStore.get(serviceId);   // 404 if unknown

        applications.findByCitizenIdAndServiceId(citizenId, serviceId).ifPresent(existing -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You already have an application for this service");
        });

        Application application = applications.save(
                new Application(citizenId, serviceId, config.deadline()));
        recordTransition(application, null, Application.Status.PREPARING);

        // If the vault already has everything, skip straight to READY_TO_SUBMIT.
        refreshPreparationStatus(application);
        return application;
    }

    // ---------- reads ----------

    public List<Application> myApplications(UUID citizenId) {
        return applications.findByCitizenIdOrderByUpdatedAtDesc(citizenId);
    }

    public Application getOwned(UUID citizenId, UUID applicationId) {
        return applications.findByIdAndCitizenId(applicationId, citizenId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
    }

    public List<ApplicationHistory> timeline(UUID citizenId, UUID applicationId) {
        getOwned(citizenId, applicationId);   // ownership check
        return history.findByApplicationIdOrderByAtAsc(applicationId);
    }

    /** Live checklist: config requirements × what's in the vault right now. */
    public ChecklistView checklist(Application application) {
        ServiceConfig config = configStore.get(application.getServiceId());
        Set<String> owned = documentClient.getProcessedDocumentTypes(application.getCitizenId()).stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        List<ChecklistView.Item> items = config.requiredDocuments().stream()
                .map(doc -> new ChecklistView.Item(
                        doc.type(), doc.nameEn(), doc.nameHi(),
                        owned.contains(doc.type().toLowerCase()),
                        // Blocking: this missing doc is issued by another service on
                        // the platform → "get that one first".
                        owned.contains(doc.type().toLowerCase()) ? null
                                : configStore.findIssuerOf(doc.type())
                                        .map(ServiceConfig::serviceId).orElse(null)))
                .toList();

        boolean complete = items.stream().allMatch(ChecklistView.Item::have);
        String blockedBy = items.stream()
                .filter(i -> !i.have() && i.issuedByServiceId() != null)
                .map(ChecklistView.Item::issuedByServiceId)
                .findFirst().orElse(null);

        return new ChecklistView(items, complete, blockedBy);
    }

    public record ChecklistView(List<Item> items, boolean complete, String blockedByServiceId) {
        public record Item(String type, String nameEn, String nameHi,
                           boolean have, String issuedByServiceId) {}
    }

    // ---------- transitions ----------

    /** Citizen-reported transitions (submitted at the official portal, department updates…). */
    @Transactional
    public Application updateStatus(UUID citizenId, UUID applicationId, Application.Status target) {
        Application application = getOwned(citizenId, applicationId);
        Application.Status from = application.getStatus();

        if (!isValidTransition(from, target)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot move from " + from + " to " + target);
        }

        application.moveTo(target);
        applications.save(application);
        recordTransition(application, from, target);
        return application;
    }

    /**
     * Called when a `document.processed` event arrives: if a PREPARING application's
     * checklist just became complete, promote it — the citizen sees their application
     * unblock itself moments after an upload finishes. (Event-driven UX, spec §8.6.)
     */
    @Transactional
    public void onDocumentProcessed(UUID citizenId) {
        for (Application application : applications.findByCitizenIdAndStatus(
                citizenId, Application.Status.PREPARING)) {
            refreshPreparationStatus(application);
        }
    }

    private void refreshPreparationStatus(Application application) {
        if (checklist(application).complete()
                && application.getStatus() == Application.Status.PREPARING) {
            Application.Status from = application.getStatus();
            application.moveTo(Application.Status.READY_TO_SUBMIT);
            applications.save(application);
            recordTransition(application, from, Application.Status.READY_TO_SUBMIT);
            log.info("Application {} auto-promoted to READY_TO_SUBMIT", application.getId());
        }
    }

    @Transactional
    public Application saveForm(UUID citizenId, UUID applicationId, String formDataJson) {
        Application application = getOwned(citizenId, applicationId);
        application.saveForm(formDataJson);
        return applications.save(application);
    }

    // ---------- helpers ----------

    /**
     * Forward-only flow, with two allowances: REJECTED can be re-attempted
     * (→ SUBMITTED after fixing issues), and SUBMITTED can be corrected back
     * to READY_TO_SUBMIT if the citizen marked it by mistake.
     */
    private boolean isValidTransition(Application.Status from, Application.Status to) {
        return switch (from) {
            case PREPARING -> to == Application.Status.READY_TO_SUBMIT;
            case READY_TO_SUBMIT -> to == Application.Status.SUBMITTED;
            case SUBMITTED -> to == Application.Status.UNDER_REVIEW
                    || to == Application.Status.READY_TO_SUBMIT;
            case UNDER_REVIEW -> to == Application.Status.COMPLETED
                    || to == Application.Status.REJECTED;
            case REJECTED -> to == Application.Status.SUBMITTED;
            case COMPLETED -> false;
        };
    }

    private void recordTransition(Application application,
                                  Application.Status from, Application.Status to) {
        history.save(new ApplicationHistory(application.getId(),
                from == null ? null : from.name(), to.name()));
        events.statusChanged(
                application.getCitizenId(), application.getId(), application.getServiceId(),
                configStore.get(application.getServiceId()).name("en"),
                from == null ? null : from.name(), to.name());
    }
}
