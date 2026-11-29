package ca.maajala.transitpulse.delay;

/**
 * How a route has been doing over a time window.
 *
 * @param routeShortName   rider-facing route number (e.g. "99"), or null when unknown
 * @param routeLongName    rider-facing route name (e.g. "Mainline"), or null when unknown
 * @param onTimePercentage share of observations inside the on-time window, 0-100, one decimal
 */
public record RouteSummary(
        String routeId,
        String routeShortName,
        String routeLongName,
        long observations,
        int averageDelaySeconds,
        int maxDelaySeconds,
        double onTimePercentage) {

    static RouteSummary from(RouteSummaryRow row, RouteNames names) {
        long total = row.observations();
        double onTime = total == 0 ? 0.0 : Math.round(row.onTimeObservations() * 1000.0 / total) / 10.0;
        RouteNames.Name name = names.lookup(row.routeId()).orElse(null);
        return new RouteSummary(
                row.routeId(),
                name == null ? null : name.shortName(),
                name == null ? null : name.longName(),
                total,
                (int) Math.round(row.averageDelaySeconds()),
                row.maxDelaySeconds(),
                onTime);
    }
}
