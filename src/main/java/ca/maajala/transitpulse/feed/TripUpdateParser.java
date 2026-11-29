package ca.maajala.transitpulse.feed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.transit.realtime.GtfsRealtime.FeedEntity;
import com.google.transit.realtime.GtfsRealtime.FeedMessage;
import com.google.transit.realtime.GtfsRealtime.TripDescriptor;
import com.google.transit.realtime.GtfsRealtime.TripUpdate;
import com.google.transit.realtime.GtfsRealtime.TripUpdate.StopTimeUpdate;
import org.springframework.stereotype.Component;

/**
 * Turns a GTFS-realtime TripUpdates message into {@link StopDelay}s.
 *
 * <p>Rules: cancelled trips are ignored entirely; skipped stops and stops with no data are
 * ignored; the arrival delay is preferred and the departure delay is used as a fallback.
 * Stops that only give a predicted time (no delay) are skipped, because turning a time into
 * a delay needs the static schedule, which this service doesn't load yet.
 */
@Component
public class TripUpdateParser {

    public FeedSnapshot parse(byte[] bytes) {
        FeedMessage message;
        try {
            message = FeedMessage.parseFrom(bytes);
        } catch (InvalidProtocolBufferException e) {
            throw new FeedException("Feed is not valid GTFS-realtime data", e);
        }
        if (!message.getHeader().hasTimestamp()) {
            throw new FeedException("Feed header has no timestamp");
        }

        Instant feedTimestamp = Instant.ofEpochSecond(message.getHeader().getTimestamp());
        List<StopDelay> delays = new ArrayList<>();
        int skipped = 0;

        for (FeedEntity entity : message.getEntityList()) {
            if (!entity.hasTripUpdate()) {
                continue;
            }
            TripUpdate update = entity.getTripUpdate();
            TripDescriptor trip = update.getTrip();

            if (isCancelled(trip) || trip.getRouteId().isBlank() || trip.getTripId().isBlank()) {
                skipped += update.getStopTimeUpdateCount();
                continue;
            }

            for (StopTimeUpdate stop : update.getStopTimeUpdateList()) {
                Integer delay = delayOf(stop);
                if (delay == null || stop.getStopId().isBlank()) {
                    skipped++;
                    continue;
                }
                delays.add(new StopDelay(trip.getRouteId(), trip.getTripId(), stop.getStopId(), delay));
            }
        }
        return new FeedSnapshot(feedTimestamp, delays, skipped);
    }

    private static boolean isCancelled(TripDescriptor trip) {
        return trip.hasScheduleRelationship()
                && trip.getScheduleRelationship() == TripDescriptor.ScheduleRelationship.CANCELED;
    }

    /** Returns the stop's delay in seconds, or null when the stop has no usable delay. */
    private static Integer delayOf(StopTimeUpdate stop) {
        if (stop.hasScheduleRelationship()
                && stop.getScheduleRelationship() != StopTimeUpdate.ScheduleRelationship.SCHEDULED) {
            return null;
        }
        if (stop.hasArrival() && stop.getArrival().hasDelay()) {
            return stop.getArrival().getDelay();
        }
        if (stop.hasDeparture() && stop.getDeparture().hasDelay()) {
            return stop.getDeparture().getDelay();
        }
        return null;
    }
}
