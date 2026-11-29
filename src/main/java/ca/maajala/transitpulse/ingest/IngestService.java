package ca.maajala.transitpulse.ingest;

import java.time.Clock;
import java.util.List;

import ca.maajala.transitpulse.delay.DelayObservation;
import ca.maajala.transitpulse.delay.DelayObservationRepository;
import ca.maajala.transitpulse.feed.FeedSnapshot;
import ca.maajala.transitpulse.feed.FeedSource;
import ca.maajala.transitpulse.feed.TripUpdateParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Downloads the feed, parses it, and stores new delay observations. */
@Service
public class IngestService {

    private static final Logger log = LoggerFactory.getLogger(IngestService.class);

    private final FeedSource feedSource;
    private final TripUpdateParser parser;
    private final DelayObservationRepository observations;
    private final IngestRunRepository runs;
    private final Clock clock;

    public IngestService(FeedSource feedSource,
                         TripUpdateParser parser,
                         DelayObservationRepository observations,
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

        List<DelayObservation> rows = snapshot.delays().stream()
                .map(d -> new DelayObservation(d.routeId(), d.tripId(), d.stopId(), d.delaySeconds(),
                        snapshot.feedTimestamp()))
                .toList();
        observations.saveAll(rows);
        runs.save(new IngestRun(snapshot.feedTimestamp(), clock.instant(), rows.size()));

        log.info("Stored {} delay observations from snapshot {} ({} skipped)",
                rows.size(), snapshot.feedTimestamp(), snapshot.skipped());
        return new IngestResult(snapshot.feedTimestamp(), rows.size(), snapshot.skipped(), false);
    }
}
