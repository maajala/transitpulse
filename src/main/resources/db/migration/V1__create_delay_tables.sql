-- One row per feed snapshot we have processed, so the same snapshot is never stored twice.
CREATE TABLE ingest_run (
    id              BIGSERIAL PRIMARY KEY,
    feed_timestamp  TIMESTAMPTZ NOT NULL UNIQUE,
    ingested_at     TIMESTAMPTZ NOT NULL,
    observations    INTEGER     NOT NULL
);

-- One row per (trip, stop) delay prediction found in a feed snapshot.
CREATE TABLE delay_observation (
    id              BIGSERIAL PRIMARY KEY,
    route_id        VARCHAR(64)  NOT NULL,
    trip_id         VARCHAR(128) NOT NULL,
    stop_id         VARCHAR(64)  NOT NULL,
    delay_seconds   INTEGER      NOT NULL,
    observed_at     TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_delay_route_time ON delay_observation (route_id, observed_at DESC);
CREATE INDEX idx_delay_stop_time  ON delay_observation (stop_id, observed_at DESC);
