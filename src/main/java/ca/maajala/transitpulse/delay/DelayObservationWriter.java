package ca.maajala.transitpulse.delay;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import ca.maajala.transitpulse.feed.StopDelay;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Writes delay observations with a Postgres upsert: one row per (trip, stop, service day),
 * updated each time a newer prediction arrives. Plain JDBC in batches, since JPA has no
 * portable "insert or update" and saving thousands of entities one by one would be slow.
 */
@Repository
public class DelayObservationWriter {

    private static final String UPSERT = """
            INSERT INTO delay_observation (route_id, trip_id, stop_id, service_date, delay_seconds, observed_at)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (trip_id, stop_id, service_date) DO UPDATE
            SET route_id = EXCLUDED.route_id,
                delay_seconds = EXCLUDED.delay_seconds,
                observed_at = EXCLUDED.observed_at
            WHERE delay_observation.observed_at <= EXCLUDED.observed_at
            """;

    private static final int BATCH_SIZE = 500;

    private final JdbcTemplate jdbc;

    public DelayObservationWriter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Inserts new (trip, stop, day) rows and updates existing ones with newer predictions. */
    public void upsert(List<StopDelay> delays, Instant observedAt) {
        Timestamp observed = Timestamp.from(observedAt);
        jdbc.batchUpdate(UPSERT, delays, BATCH_SIZE, (ps, d) -> {
            ps.setString(1, d.routeId());
            ps.setString(2, d.tripId());
            ps.setString(3, d.stopId());
            ps.setDate(4, Date.valueOf(d.serviceDate()));
            ps.setInt(5, d.delaySeconds());
            ps.setTimestamp(6, observed);
        });
    }

    /**
     * Deletes observations last updated before the cutoff, and the matching ingest history.
     * Returns how many observations were removed.
     */
    public int deleteObservedBefore(Instant cutoff) {
        Timestamp before = Timestamp.from(cutoff);
        jdbc.update("DELETE FROM ingest_run WHERE ingested_at < ?", before);
        return jdbc.update("DELETE FROM delay_observation WHERE observed_at < ?", before);
    }
}
