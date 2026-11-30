# TransitPulse

A Spring Boot service that tracks how late transit vehicles are running. It reads a
[GTFS-realtime](https://gtfs.org/realtime/) TripUpdates feed, stores every delay prediction in
PostgreSQL, and serves per-route and per-stop delay stats over a REST API.

**Live:** [dashboard](https://transitpulse-web.vercel.app) · [API](https://transitpulse-qpco.onrender.com/api/routes/summary?window=PT1H), collecting Guelph Transit data every minute.

## What it does

- **Ingests live feeds**: polls any GTFS-realtime TripUpdates feed (or runs on demand) and skips
  cancelled trips, skipped stops and implausible values.
- **Works when feeds don't publish delays**: if a stop has no `delay`, the delay is computed as the
  predicted `time` minus the `scheduled_time` (Guelph Transit publishes it this way).
- **Bounded storage**: one row per trip, stop and service day, updated in place with each newer
  prediction (Postgres upsert). The last update before the bus arrives is its actual delay, and
  storage grows with the timetable rather than with every 30-second poll. A nightly job deletes
  data older than the retention window (14 days by default).
- **Route names riders know**: the API returns `routeShortName` / `routeLongName` ("99 Mainline")
  from a small CSV. Guelph's published schedule uses older route ids than its live feed, so the
  mapping was built by matching each live route to the published route serving the same stops
  (`scripts/match_route_names.py`); unknown routes fall back to the raw id.
- **Never re-processes a snapshot**: each feed snapshot is ingested once, keyed by its header timestamp.
- **Answers "how late is it?"**: average/max delay and on-time percentage per route, plus raw
  delays for a route or stop over any window from 1 minute to 7 days.
- **On time** uses the standard transit definition: no more than 1 minute early or 5 minutes late.

## Tech

Java 21 · Spring Boot 3.5 (Web, Data JPA, Validation, Actuator) · PostgreSQL 16 · Flyway ·
GTFS-realtime protobuf bindings · JUnit 5, Mockito, Testcontainers · Docker · GitHub Actions ·
Render · Supabase

Data: [Guelph Transit](https://guelph.ca/living/getting-around/bus/) real-time feed, used under the
City of Guelph's open data terms.

## How it fits together

```
GTFS-rt feed ──> ResourceFeedSource ──> TripUpdateParser ──> IngestService ──> Postgres
 (https/file/      (raw bytes)          (StopDelay list)     (dedupe + save)      │
  classpath)                                                                       │
                     DelayController <── DelayService <── DelayObservationRepository
                       (REST/JSON)        (windows, stats)     (JPQL aggregates)
```

## Run it locally

You need Java 21, Maven and Docker.

```bash
docker compose up -d          # Postgres on localhost:5434
mvn spring-boot:run           # API on http://localhost:8080
```

Load the bundled sample feed and look at the results:

```bash
curl -X POST localhost:8080/api/ingest
curl "localhost:8080/api/routes/summary?window=PT24H"
curl "localhost:8080/api/routes/504/delays?window=PT24H"
```

The sample snapshot is dated 2026-11-28 17:30 UTC, so use a wide window (`PT24H`) when trying it.

### Use live Guelph Transit data

Guelph Transit's TripUpdates feed is open and needs no API key:

```bash
FEED_LOCATION=https://glphprdtmgtfs.glphtrpcloud.com/tmgtfsrealtimewebservice/tripupdate/tripupdates.pb \
FEED_POLLING_ENABLED=true \
mvn spring-boot:run
```

It polls every 30 seconds. After a minute or two, `curl "localhost:8080/api/routes/summary?window=PT1H"`
shows real routes. Any other agency's TripUpdates feed works the same way; set `FEED_TIME_ZONE` if it
isn't in Eastern time.

| Setting | Default | Meaning |
|---|---|---|
| `FEED_LOCATION` | bundled sample feed | `classpath:`, `file:` or `https:` location of the feed |
| `FEED_POLLING_ENABLED` | `false` | poll automatically (and run the nightly cleanup) |
| `FEED_POLL_INTERVAL` | `PT30S` | time between polls |
| `FEED_TIME_ZONE` | `America/Toronto` | agency time zone, used to decide a trip's service day |
| `FEED_RETENTION` | `P14D` | how long observations are kept |
| `FEED_ROUTE_NAMES` | bundled Guelph names | CSV of `route_id,short_name,long_name`; blank for none |

## Deploy

TransitPulse runs on free tiers: **Render** (the app, from the Dockerfile via `render.yaml`),
**Supabase** (Postgres), and an uptime monitor that calls `/actuator/health` every 5 minutes so
Render's free instance doesn't sleep (polling the feed is outbound traffic, which doesn't count as
activity). In production it polls Guelph Transit every 60 seconds and keeps 7 days of data.

Set these in Render when creating the Blueprint:

| Variable | Example |
|---|---|
| `DB_URL` | `jdbc:postgresql://aws-0-ca-central-1.pooler.supabase.com:5432/postgres?sslmode=require` |
| `DB_USER` | `postgres.<project-ref>` |
| `DB_PASSWORD` | your Supabase database password |
| `CORS_ALLOWED_ORIGINS` | `https://transitpulse-web.vercel.app` |

## API

| Method | Path | What it returns |
|---|---|---|
| GET | `/api/routes/summary?window=PT1H` | Per-route observations, average/max delay, on-time %, worst first |
| GET | `/api/routes/{routeId}/delays?window=PT1H` | Recent delay observations for a route |
| GET | `/api/stops/{stopId}/delays?window=PT1H` | Recent delay observations for a stop |
| POST | `/api/ingest` | Pulls the feed now; reports how many observations were stored |
| GET | `/actuator/health` | Health check |

`window` is an ISO-8601 duration (`PT30M`, `PT2H`), default `PT1H`. Errors come back as
`application/problem+json`.

Example summary entry:

```json
{ "routeId": "3016", "routeShortName": "99", "routeLongName": "Mainline", "observations": 12, "averageDelaySeconds": 389, "maxDelaySeconds": 592, "onTimePercentage": 16.7 }
```

## Tests

```bash
mvn test      # unit + web-layer tests (no Docker needed)
mvn verify    # also runs the end-to-end test against a real Postgres via Testcontainers
```

- `TripUpdateParserTest`: parsing rules and edge cases (delays from `scheduled_time`, service days
  across midnight, implausible values), using feeds built in code
- `PunctualityTest`, `RouteSummaryTest`: on-time boundaries and rounding
- `DelayControllerTest`: HTTP contract and error responses
- `TransitPulseIT`: ingest, duplicate snapshots, summaries and windows, upserts that ignore stale
  snapshots, and retention cleanup, end to end

## Sample data

`src/main/resources/feeds/sample-trip-updates.pb` is generated by `scripts/make_sample_feed.py`
(needs `pip install gtfs-realtime-bindings`). It includes Toronto-style route ids plus a cancelled
trip, a skipped stop and a time-only prediction to exercise the skip rules.

## Roadmap

- Load the static GTFS schedule for feeds that publish neither `delay` nor `scheduled_time`
- Hourly rollups and trends per route
- React + TypeScript dashboard (TransitPulse Web)
