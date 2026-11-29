package ca.maajala.transitpulse.feed;

import java.time.Instant;
import java.util.List;

/**
 * Everything useful we pulled out of one feed download.
 *
 * @param feedTimestamp when the agency generated the snapshot (from the feed header)
 * @param delays        usable delay predictions
 * @param skipped       stop updates we ignored (cancelled trips, skipped stops, missing data)
 */
public record FeedSnapshot(Instant feedTimestamp, List<StopDelay> delays, int skipped) {

    public FeedSnapshot {
        delays = List.copyOf(delays);
    }
}
