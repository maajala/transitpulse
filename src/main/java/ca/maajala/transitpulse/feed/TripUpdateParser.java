package ca.maajala.transitpulse.feed;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.UnknownFieldSet;
import com.google.transit.realtime.GtfsRealtime.FeedEntity;
import com.google.transit.realtime.GtfsRealtime.FeedMessage;
import com.google.transit.realtime.GtfsRealtime.TripDescriptor;
import com.google.transit.realtime.GtfsRealtime.TripUpdate;
import com.google.transit.realtime.GtfsRealtime.TripUpdate.StopTimeEvent;
import com.google.transit.realtime.GtfsRealtime.TripUpdate.StopTimeUpdate;

/**
 * Turns a GTFS-realtime TripUpdates message into {@link StopDelay}s.
 *
 * <p>Where the delay comes from, in order of preference:
 * <ol>
 *   <li>the arrival's {@code delay}, then the departure's {@code delay};</li>
 *   <li>predicted {@code time} minus {@code scheduled_time} (arrival, then departure). Some
 *       agencies, Guelph Transit among them, publish predicted and scheduled times but no
 *       delay.</li>
 * </ol>
 * Cancelled trips, skipped stops, stops with no usable times, and implausible delays (more than
 * {@value #MAX_ABS_DELAY_SECONDS} seconds either way, which means bad data) are skipped.
 */
public class TripUpdateParser {

    /** Anything beyond 3 hours early or late is a data error, not a delay. */
    static final int MAX_ABS_DELAY_SECONDS = 3 * 60 * 60;

    /**
     * Field number of {@code StopTimeEvent.scheduled_time} in gtfs-realtime.proto. The Java
     * bindings on Maven Central predate this field, so protobuf keeps it as an unknown field and
     * we read it from there. If the bindings are upgraded to a version that knows the field,
     * switch this to {@code event.hasScheduledTime()} / {@code event.getScheduledTime()}.
     */
    static final int SCHEDULED_TIME_FIELD = 4;

    private static final DateTimeFormatter GTFS_DATE = DateTimeFormatter.BASIC_ISO_DATE; // yyyyMMdd

    private final ZoneId agencyZone;

    /** @param agencyZone the transit agency's time zone, used to work out a trip's service date */
    public TripUpdateParser(ZoneId agencyZone) {
        this.agencyZone = agencyZone;
    }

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
        LocalDate feedDate = feedTimestamp.atZone(agencyZone).toLocalDate();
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
            LocalDate serviceDate = serviceDate(trip, feedDate);

            for (StopTimeUpdate stop : update.getStopTimeUpdateList()) {
                Integer delay = delayOf(stop);
                if (delay == null || stop.getStopId().isBlank()) {
                    skipped++;
                    continue;
                }
                delays.add(new StopDelay(trip.getRouteId(), trip.getTripId(), stop.getStopId(), serviceDate, delay));
            }
        }
        return new FeedSnapshot(feedTimestamp, delays, skipped);
    }

    private static boolean isCancelled(TripDescriptor trip) {
        return trip.hasScheduleRelationship()
                && trip.getScheduleRelationship() == TripDescriptor.ScheduleRelationship.CANCELED;
    }

    /** The trip's start_date when the feed gives one, otherwise the feed's date in the agency's zone. */
    private static LocalDate serviceDate(TripDescriptor trip, LocalDate feedDate) {
        if (trip.hasStartDate()) {
            try {
                return LocalDate.parse(trip.getStartDate(), GTFS_DATE);
            } catch (DateTimeParseException ignored) {
                // malformed start_date: fall back to the feed date
            }
        }
        return feedDate;
    }

    /** Returns the stop's delay in seconds, or null when the stop has no usable delay. */
    private static Integer delayOf(StopTimeUpdate stop) {
        if (stop.hasScheduleRelationship()
                && stop.getScheduleRelationship() != StopTimeUpdate.ScheduleRelationship.SCHEDULED) {
            return null;
        }
        Long delay = null;
        if (stop.hasArrival() && stop.getArrival().hasDelay()) {
            delay = (long) stop.getArrival().getDelay();
        } else if (stop.hasDeparture() && stop.getDeparture().hasDelay()) {
            delay = (long) stop.getDeparture().getDelay();
        } else if (stop.hasArrival() && predictedMinusScheduled(stop.getArrival()) != null) {
            delay = predictedMinusScheduled(stop.getArrival());
        } else if (stop.hasDeparture()) {
            delay = predictedMinusScheduled(stop.getDeparture());
        }
        if (delay == null || Math.abs(delay) > MAX_ABS_DELAY_SECONDS) {
            return null;
        }
        return delay.intValue();
    }

    private static Long predictedMinusScheduled(StopTimeEvent event) {
        Long scheduled = scheduledTime(event);
        if (!event.hasTime() || scheduled == null) {
            return null;
        }
        return event.getTime() - scheduled;
    }

    private static Long scheduledTime(StopTimeEvent event) {
        UnknownFieldSet unknown = event.getUnknownFields();
        if (!unknown.hasField(SCHEDULED_TIME_FIELD)) {
            return null;
        }
        List<Long> values = unknown.getField(SCHEDULED_TIME_FIELD).getVarintList();
        return values.isEmpty() ? null : values.get(values.size() - 1);
    }
}
