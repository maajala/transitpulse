package ca.maajala.transitpulse.delay;

/** Raw per-route aggregate straight from the database query. */
public record RouteSummaryRow(
        String routeId,
        Long observations,
        Double averageDelaySeconds,
        Integer maxDelaySeconds,
        Long onTimeObservations) {
}
