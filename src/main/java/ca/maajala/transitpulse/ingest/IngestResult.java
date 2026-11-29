package ca.maajala.transitpulse.ingest;

import java.time.Instant;

/**
 * Outcome of one ingest attempt.
 *
 * @param feedTimestamp when the agency generated the snapshot
 * @param stored        delay predictions written or updated (0 when the snapshot was already stored)
 * @param skipped       stop updates the parser ignored
 * @param duplicate     true when this snapshot had already been ingested
 */
public record IngestResult(Instant feedTimestamp, int stored, int skipped, boolean duplicate) {
}
