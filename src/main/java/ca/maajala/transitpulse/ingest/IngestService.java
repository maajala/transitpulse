package ca.maajala.transitpulse.ingest;

import java.time.Clock;

import ca.maajala.transitpulse.delay.DelayObservationWriter;
import ca.maajala.transitpulse.feed.FeedSnapshot;
import ca.maajala.transitpulse.feed.FeedSource;
import ca.maajala.transitpulse.feed.TripUpdateParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Downloads the feed, parses it, and upserts the latest prediction for each trip and stop. */
@Service
public class IngestService {

    private static final Logger log = LoggerFactory.getLogger(IngestService.class);

    private final FeedSource feedSource;
    private final TripUpdateParser parser;
    private final DelayObservationWriter observations;
    private final IngestRunRepository runs;
    private final Clock clock;

    public IngestService(FeedSource feedSource,
                         TripUpdateParser parser,
                         DelayObservationWriter observations,
                         IngestRunRepository runs,
                         Clock clock) {
        this.feedSource = feedSource;
        this.parser = parser;
        this.observations = observations;
        this.runs = runs;
        this.clock = clock;
    }

    @Transactional
    public IngestResult ingest() {
        FeedSnapshot snapshot = parser.parse(feedSource.fetch());

        if (runs.existsByFeedTimestamp(snapshot.feedTimestamp())) {
            log.debug("Feed snapshot {} already stored, skipping", snapshot.feedTimestamp());
            return new IngestResult(snapshot.feedTimestamp(), 0, snapshot.skipped(), true);
        }

        int count = snapshot.delays().size();
        observations.upsert(snapshot.delays(), snapshot.feedTimestamp());
        runs.save(new IngestRun(snapshot.feedTimestamp(), clock.instant(), count));

        log.info("Stored {} delay predictions from snapshot {} ({} skipped)",
                count, snapshot.feedTimestamp(), snapshot.skipped());
        return new IngestResult(snapshot.feedTimestamp(), count, snapshot.skipped(), false);
    }
}
