-- Live feeds repeat the same (trip, stop) prediction in every snapshot, updated as the bus moves.
-- Keep one row per trip, stop and service day, and update it in place: the last prediction
-- before the bus reaches the stop is effectively its real delay, and storage stays bounded by
-- the number of scheduled stops per day instead of growing with every poll.

ALTER TABLE delay_observation ADD COLUMN service_date DATE;

UPDATE delay_observation
SET service_date = (observed_at AT TIME ZONE 'America/Toronto')::date;

ALTER TABLE delay_observation ALTER COLUMN service_date SET NOT NULL;

-- Collapse any existing duplicates, keeping the most recent row.
DELETE FROM delay_observation a
USING delay_observation b
WHERE a.trip_id = b.trip_id
  AND a.stop_id = b.stop_id
  AND a.service_date = b.service_date
  AND (a.observed_at, a.id) < (b.observed_at, b.id);

ALTER TABLE delay_observation
    ADD CONSTRAINT uq_delay_trip_stop_day UNIQUE (trip_id, stop_id, service_date);

-- Used by the nightly retention cleanup.
CREATE INDEX idx_delay_observed_at ON delay_observation (observed_at);
