package ca.maajala.transitpulse.ingest;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;

public interface IngestRunRepository extends JpaRepository<IngestRun, Long> {

    boolean existsByFeedTimestamp(Instant feedTimestamp);
}
