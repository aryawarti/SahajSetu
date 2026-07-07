package com.sahajsetu.application.events;

import com.sahajsetu.application.config.ServiceConfigStore;
import com.sahajsetu.application.tracking.Application;
import com.sahajsetu.application.tracking.ApplicationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Daily sweep: any not-yet-submitted application whose deadline is within N days
 * gets an `application.deadline.approaching` event ("Scholarship deadline in 6 days").
 *
 * The event's id is deterministic per application+day, so even if the sweep runs
 * multiple times, notification-service stores only one reminder per day.
 */
@Component
public class DeadlineSweep {

    private static final Logger log = LoggerFactory.getLogger(DeadlineSweep.class);

    private final ApplicationRepository applications;
    private final ServiceConfigStore configStore;
    private final EventPublisher events;
    private final int remindWithinDays;

    public DeadlineSweep(ApplicationRepository applications,
                         ServiceConfigStore configStore,
                         EventPublisher events,
                         @Value("${sahajsetu.deadlines.remind-within-days}") int remindWithinDays) {
        this.applications = applications;
        this.configStore = configStore;
        this.events = events;
        this.remindWithinDays = remindWithinDays;
    }

    /** 8:00 every morning, plus once shortly after startup (initialDelay via fixed date check). */
    @Scheduled(cron = "0 0 8 * * *")
    public void remindApproachingDeadlines() {
        sweep();
    }

    /** Also run once a minute after boot so demos don't wait for 8am. */
    @Scheduled(initialDelay = 60_000, fixedDelay = Long.MAX_VALUE)
    public void initialSweep() {
        sweep();
    }

    private void sweep() {
        List<Application> candidates = applications.findByStatusInAndDeadlineIsNotNull(
                List.of(Application.Status.PREPARING, Application.Status.READY_TO_SUBMIT));

        LocalDate today = LocalDate.now();
        for (Application application : candidates) {
            long daysLeft = ChronoUnit.DAYS.between(today, application.getDeadline());
            if (daysLeft >= 0 && daysLeft <= remindWithinDays) {
                events.deadlineApproaching(
                        application.getCitizenId(), application.getId(), application.getServiceId(),
                        configStore.get(application.getServiceId()).name("en"),
                        application.getDeadline(), daysLeft);
            }
        }
        log.info("Deadline sweep done ({} candidate application(s))", candidates.size());
    }
}
