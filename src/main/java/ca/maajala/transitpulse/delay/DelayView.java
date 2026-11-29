package ca.maajala.transitpulse.delay;

import java.time.Instant;

/** A delay observation as returned by the API. */
public record DelayView(
        String routeId,
        String tripId,
        String stopId,
        int delaySeconds,
        Punctuality punctuality,
        Instant observedAt) {

    static DelayView from(DelayObservation o) {
        return new DelayView(o.getRouteId(), o.getTripId(), o.getStopId(), o.getDelaySeconds(),
                Punctuality.of(o.getDelaySeconds()), o.getObservedAt());
    }
}
