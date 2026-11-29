package ca.maajala.transitpulse.ingest;

import java.time.Clock;
import java.time.Duration;

import ca.maajala.transitpulse.config.FeedProperties;
import ca.maajala.transitpulse.delay.DelayObservationWriter;
import ca.maajala.transitpulse.feed.FeedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls the feed on a fixed delay and trims old data once a day. Only active when
 * {@code transitpulse.feed.polling-enabled=true}, so tests and local runs stay quiet unless you
 * turn it on.
 */
@Component
@ConditionalOnProperty(prefix = "transitpulse.feed", name = "polling-enabled", havingValue = "true")
public class IngestScheduler {

    private static final Logger log = LoggerFactory.getLogger(IngestScheduler.class);

    private final IngestService ingestService;
    private final DelayObservationWriter observations;
    private final Duration retention;
    private final Clock clock;

    public IngestScheduler(IngestService ingestService, DelayObservationWriter observations,
                           FeedProperties properties, Clock clock) {
        this.ingestService = ingestService;
        this.observations = observations;
        this.retention = properties.retention();
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${transitpulse.feed.poll-interval}")
    public void poll() {
        try {
            ingestService.ingest();
        } catch (FeedException e) {
            // A bad download shouldn't stop future polls; log it and try again next time.
            log.warn("Feed poll failed: {}", e.getMessage());
        }
    }

    /** Every night at 03:30 UTC (late evening in Toronto), drop observations past the retention window. */
    @Scheduled(cron = "0 30 3 * * *")
    public void deleteOldObservations() {
        int removed = observations.deleteObservedBefore(clock.instant().minus(retention));
        log.info("Retention cleanup removed {} observations older than {}", removed, retention);
    }
}
