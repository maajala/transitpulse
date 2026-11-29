package ca.maajala.transitpulse.ingest;

import ca.maajala.transitpulse.feed.FeedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls the feed on a fixed delay. Only active when {@code transitpulse.feed.polling-enabled=true},
 * so tests and local runs stay quiet unless you turn it on.
 */
@Component
@ConditionalOnProperty(prefix = "transitpulse.feed", name = "polling-enabled", havingValue = "true")
public class IngestScheduler {

    private static final Logger log = LoggerFactory.getLogger(IngestScheduler.class);

    private final IngestService ingestService;

    public IngestScheduler(IngestService ingestService) {
        this.ingestService = ingestService;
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
}
