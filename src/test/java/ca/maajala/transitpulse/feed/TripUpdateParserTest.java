package ca.maajala.transitpulse.feed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;

import com.google.transit.realtime.GtfsRealtime.FeedEntity;
import com.google.transit.realtime.GtfsRealtime.FeedHeader;
import com.google.transit.realtime.GtfsRealtime.FeedMessage;
import com.google.transit.realtime.GtfsRealtime.TripDescriptor;
import com.google.transit.realtime.GtfsRealtime.TripUpdate;
import com.google.transit.realtime.GtfsRealtime.TripUpdate.StopTimeEvent;
import com.google.transit.realtime.GtfsRealtime.TripUpdate.StopTimeUpdate;
import org.junit.jupiter.api.Test;

class TripUpdateParserTest {

    private static final long FEED_TIME = 1_795_887_000L; // 2026-11-28T17:30:00Z

    private final TripUpdateParser parser = new TripUpdateParser();

    @Test
    void readsArrivalDelaysAndFeedTimestamp() {
        FeedMessage feed = feed(tripUpdate("504", "504-trip-1",
                stop("504001", StopTimeEvent.newBuilder().setDelay(120), null),
                stop("504002", StopTimeEvent.newBuilder().setDelay(-30), null)));

        FeedSnapshot snapshot = parser.parse(feed.toByteArray());

        assertThat(snapshot.feedTimestamp()).isEqualTo(Instant.ofEpochSecond(FEED_TIME));
        assertThat(snapshot.delays()).containsExactly(
                new StopDelay("504", "504-trip-1", "504001", 120),
                new StopDelay("504", "504-trip-1", "504002", -30));
        assertThat(snapshot.skipped()).isZero();
    }

    @Test
    void fallsBackToDepartureDelayWhenArrivalHasNone() {
        FeedMessage feed = feed(tripUpdate("29", "29-trip-1",
                stop("29001", StopTimeEvent.newBuilder().setTime(FEED_TIME + 60), StopTimeEvent.newBuilder().setDelay(45))));

        assertThat(parser.parse(feed.toByteArray()).delays())
                .containsExactly(new StopDelay("29", "29-trip-1", "29001", 45));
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
