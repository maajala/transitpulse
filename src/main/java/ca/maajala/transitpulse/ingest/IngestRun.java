package ca.maajala.transitpulse.ingest;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Records that a feed snapshot was stored, so polling the same snapshot twice is a no-op. */
@Entity
@Table(name = "ingest_run")
public class IngestRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "feed_timestamp", nullable = false, unique = true)
    private Instant feedTimestamp;

    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    @Column(name = "observations", nullable = false)
    private int observations;

    protected IngestRun() {
        // for JPA
    }

    public IngestRun(Instant feedTimestamp, Instant ingestedAt, int observations) {
        this.feedTimestamp = feedTimestamp;
        this.ingestedAt = ingestedAt;
        this.observations = observations;
    }

    public Long getId() {
        return id;
    }

    public Instant getFeedTimestamp() {
        return feedTimestamp;
    }

    public Instant getIngestedAt() {
        return ingestedAt;
    }

    public int getObservations() {
        return observations;
    }
}
