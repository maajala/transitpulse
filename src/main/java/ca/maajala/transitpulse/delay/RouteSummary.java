package ca.maajala.transitpulse.delay;

/**
 * How a route has been doing over a time window.
 *
 * @param onTimePercentage share of observations inside the on-time window, 0-100, one decimal
 */
public record RouteSummary(
        String routeId,
        long observations,
        int averageDelaySeconds,
        int maxDelaySeconds,
        double onTimePercentage) {

    static RouteSummary from(RouteSummaryRow row) {
        long total = row.observations();
        double onTime = total == 0 ? 0.0 : Math.round(row.onTimeObservations() * 1000.0 / total) / 10.0;
        return new RouteSummary(
                row.routeId(),
                total,
                (int) Math.round(row.averageDelaySeconds()),
                row.maxDelaySeconds(),
                onTime);
    }
}
