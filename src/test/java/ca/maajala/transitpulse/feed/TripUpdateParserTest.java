package ca.maajala.transitpulse.feed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import com.google.protobuf.UnknownFieldSet;
import com.google.transit.realtime.GtfsRealtime.FeedEntity;
import com.google.transit.realtime.GtfsRealtime.FeedHeader;
import com.google.transit.realtime.GtfsRealtime.FeedMessage;
import com.google.transit.realtime.GtfsRealtime.TripDescriptor;
import com.google.transit.realtime.GtfsRealtime.TripUpdate;
import com.google.transit.realtime.GtfsRealtime.TripUpdate.StopTimeEvent;
import com.google.transit.realtime.GtfsRealtime.TripUpdate.StopTimeUpdate;
import org.junit.jupiter.api.Test;

class TripUpdateParserTest {

    private static final long FEED_TIME = 1_795_887_000L; // 2026-11-28T17:30:00Z = 12:30 in Toronto
    private static final LocalDate FEED_DAY = LocalDate.of(2026, 11, 28);

    private final TripUpdateParser parser = new TripUpdateParser(ZoneId.of("America/Toronto"));

    @Test
    void readsArrivalDelaysAndFeedTimestamp() {
        FeedMessage feed = feed(tripUpdate("504", "504-trip-1",
                stop("504001", StopTimeEvent.newBuilder().setDelay(120), null),
                stop("504002", StopTimeEvent.newBuilder().setDelay(-30), null)));

        FeedSnapshot snapshot = parser.parse(feed.toByteArray());

        assertThat(snapshot.feedTimestamp()).isEqualTo(Instant.ofEpochSecond(FEED_TIME));
        assertThat(snapshot.delays()).containsExactly(
                new StopDelay("504", "504-trip-1", "504001", FEED_DAY, 120),
                new StopDelay("504", "504-trip-1", "504002", FEED_DAY, -30));
        assertThat(snapshot.skipped()).isZero();
    }

    @Test
    void fallsBackToDepartureDelayWhenArrivalHasNone() {
        FeedMessage feed = feed(tripUpdate("29", "29-trip-1",
                stop("29001", StopTimeEvent.newBuilder().setTime(FEED_TIME + 60), StopTimeEvent.newBuilder().setDelay(45))));

        assertThat(parser.parse(feed.toByteArray()).delays())
                .containsExactly(new StopDelay("29", "29-trip-1", "29001", FEED_DAY, 45));
    }

    @Test
    void skipsCancelledTripsSkippedStopsAndStopsWithoutDelay() {
        TripUpdate.Builder cancelled = tripUpdate("501", "501-cancelled",
                stop("501001", StopTimeEvent.newBuilder().setDelay(600), null));
        cancelled.getTripBuilder().setScheduleRelationship(TripDescriptor.ScheduleRelationship.CANCELED);

        StopTimeUpdate.Builder skippedStop = stop("501002", StopTimeEvent.newBuilder().setDelay(60), null)
                .setScheduleRelationship(StopTimeUpdate.ScheduleRelationship.SKIPPED);
        StopTimeUpdate.Builder timeOnly = stop("501003", StopTimeEvent.newBuilder().setTime(FEED_TIME), null);

        FeedMessage feed = feed(cancelled, tripUpdate("501", "501-trip-2", skippedStop, timeOnly));

        FeedSnapshot snapshot = parser.parse(feed.toByteArray());

        assertThat(snapshot.delays()).isEmpty();
        assertThat(snapshot.skipped()).isEqualTo(3);
    }

    @Test
    void computesDelayFromPredictedAndScheduledTimesWhenNoDelayIsGiven() {
        // Guelph Transit's format: time + scheduled_time, no delay field.
        FeedMessage feed = feed(tripUpdate("3014", "484220",
                stop("901", predicted(1_795_992_630L, 1_795_992_431L), predicted(1_795_992_630L, 1_795_992_431L)),
                stop("902", predicted(1_795_992_400L, 1_795_992_480L), null)));

        assertThat(parser.parse(feed.toByteArray()).delays()).containsExactly(
                new StopDelay("3014", "484220", "901", FEED_DAY, 199),
                new StopDelay("3014", "484220", "902", FEED_DAY, -80));
    }

    @Test
    void usesDepartureTimesWhenArrivalHasNoScheduledTime() {
        FeedMessage feed = feed(tripUpdate("3014", "484220",
                stop("903", StopTimeEvent.newBuilder().setTime(FEED_TIME), predicted(FEED_TIME + 90, FEED_TIME))));

        assertThat(parser.parse(feed.toByteArray()).delays())
                .containsExactly(new StopDelay("3014", "484220", "903", FEED_DAY, 90));
    }

    @Test
    void prefersTheFeedsOwnDelayOverComputingOne() {
        StopTimeEvent.Builder both = predicted(FEED_TIME + 500, FEED_TIME).setDelay(60);
        FeedMessage feed = feed(tripUpdate("3014", "t1", stop("901", both, null)));

        assertThat(parser.parse(feed.toByteArray()).delays()).extracting(StopDelay::delaySeconds).containsExactly(60);
    }

    @Test
    void skipsImplausibleDelays() {
        long fourHours = 4 * 60 * 60;
        FeedMessage feed = feed(tripUpdate("3014", "t1", stop("901", predicted(FEED_TIME + fourHours, FEED_TIME), null)));

        FeedSnapshot snapshot = parser.parse(feed.toByteArray());

        assertThat(snapshot.delays()).isEmpty();
        assertThat(snapshot.skipped()).isEqualTo(1);
    }

    @Test
    void usesTheTripStartDateAsServiceDay() {
        TripUpdate.Builder update = tripUpdate("3014", "night-trip", stop("901", StopTimeEvent.newBuilder().setDelay(30), null));
        update.getTripBuilder().setStartDate("20261127"); // trip began the previous evening

        assertThat(parser.parse(feed(update).toByteArray()).delays())
                .extracting(StopDelay::serviceDate)
                .containsExactly(LocalDate.of(2026, 11, 27));
    }

    @Test
    void fallsBackToTheFeedsLocalDateWhenStartDateIsMissing() {
        // 03:00 UTC on Nov 29 is still Nov 28 in Toronto.
        long lateEvening = Instant.parse("2026-11-29T03:00:00Z").getEpochSecond();
        FeedMessage feed = FeedMessage.newBuilder()
                .setHeader(FeedHeader.newBuilder().setGtfsRealtimeVersion("2.0").setTimestamp(lateEvening))
                .addEntity(FeedEntity.newBuilder().setId("e").setTripUpdate(
                        tripUpdate("3014", "t1", stop("901", StopTimeEvent.newBuilder().setDelay(10), null))))
                .build();

        assertThat(parser.parse(feed.toByteArray()).delays())
                .extracting(StopDelay::serviceDate)
                .containsExactly(LocalDate.of(2026, 11, 28));
    }

    @Test
    void rejectsBytesThatAreNotGtfsRealtime() {
        byte[] garbage = "definitely not protobuf".getBytes();

        assertThatThrownBy(() -> parser.parse(garbage)).isInstanceOf(FeedException.class);
    }

    @Test
    void rejectsFeedWithoutTimestamp() {
        FeedMessage feed = FeedMessage.newBuilder()
                .setHeader(FeedHeader.newBuilder().setGtfsRealtimeVersion("2.0"))
                .build();

        assertThatThrownBy(() -> parser.parse(feed.toByteArray()))
                .isInstanceOf(FeedException.class)
                .hasMessageContaining("timestamp");
    }

    @Test
    void parsesTheBundledSampleFeed() throws IOException {
        byte[] bytes;
        try (InputStream in = getClass().getResourceAsStream("/feeds/sample-trip-updates.pb")) {
            assertThat(in).as("sample feed on classpath").isNotNull();
            bytes = in.readAllBytes();
        }

        FeedSnapshot snapshot = parser.parse(bytes);

        assertThat(snapshot.feedTimestamp()).isEqualTo(Instant.parse("2026-11-28T17:30:00Z"));
        assertThat(snapshot.delays()).hasSize(73);
        assertThat(snapshot.skipped()).isEqualTo(3);
    }

    // --- helpers for building small feeds by hand ---

    private static FeedMessage feed(TripUpdate.Builder... updates) {
        FeedMessage.Builder feed = FeedMessage.newBuilder()
                .setHeader(FeedHeader.newBuilder().setGtfsRealtimeVersion("2.0").setTimestamp(FEED_TIME));
        for (int i = 0; i < updates.length; i++) {
            feed.addEntity(FeedEntity.newBuilder().setId("e" + i).setTripUpdate(updates[i]));
        }
        return feed.build();
    }

    private static TripUpdate.Builder tripUpdate(String routeId, String tripId, StopTimeUpdate.Builder... stops) {
        TripUpdate.Builder update = TripUpdate.newBuilder()
                .setTrip(TripDescriptor.newBuilder().setRouteId(routeId).setTripId(tripId));
        for (StopTimeUpdate.Builder stop : stops) {
            update.addStopTimeUpdate(stop);
        }
        return update;
    }

    /**
     * A stop event with a predicted time and a scheduled_time. The bindings don't know
     * scheduled_time yet, so it is written the way it appears on the wire: field 4, a varint.
     */
    private static StopTimeEvent.Builder predicted(long time, long scheduledTime) {
        UnknownFieldSet scheduled = UnknownFieldSet.newBuilder()
                .addField(TripUpdateParser.SCHEDULED_TIME_FIELD,
                        UnknownFieldSet.Field.newBuilder().addVarint(scheduledTime).build())
                .build();
        return StopTimeEvent.newBuilder().setTime(time).setUnknownFields(scheduled);
    }

    private static StopTimeUpdate.Builder stop(String stopId, StopTimeEvent.Builder arrival, StopTimeEvent.Builder departure) {
        StopTimeUpdate.Builder stop = StopTimeUpdate.newBuilder().setStopId(stopId);
        if (arrival != null) {
            stop.setArrival(arrival);
        }
        if (departure != null) {
            stop.setDeparture(departure);
        }
        return stop;
    }
}
