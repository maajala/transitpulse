package ca.maajala.transitpulse.delay;

import java.time.Instant;

/** A delay observation as returned by the API. */
public record DelayView(
        String routeId,
        String routeShortName,
        String routeLongName,
        String tripId,
        String stopId,
        int delaySeconds,
        Punctuality punctuality,
        Instant observedAt) {

    static DelayView from(DelayObservation o, RouteNames names) {
        RouteNames.Name name = names.lookup(o.getRouteId()).orElse(null);
        return new DelayView(o.getRouteId(),
                name == null ? null : name.shortName(),
                name == null ? null : name.longName(),
                o.getTripId(), o.getStopId(), o.getDelaySeconds(),
                Punctuality.of(o.getDelaySeconds()), o.getObservedAt());
    }
}
