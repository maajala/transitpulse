package ca.maajala.transitpulse.delay;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

class RouteSummaryTest {

    @Test
    void roundsAverageAndOnTimePercentage() {
        RouteSummaryRow row = new RouteSummaryRow("504", 12L, 191.6, 349, 10L);

        RouteSummary summary = RouteSummary.from(row, RouteNames.none());

        assertThat(summary.averageDelaySeconds()).isEqualTo(192);
        assertThat(summary.maxDelaySeconds()).isEqualTo(349);
        assertThat(summary.onTimePercentage()).isEqualTo(83.3);
        assertThat(summary.routeShortName()).isNull();
    }

    @Test
    void addsRouteNamesWhenKnown() {
        RouteNames names = new RouteNames(Map.of("3016", new RouteNames.Name("99", "Mainline")));
        RouteSummaryRow row = new RouteSummaryRow("3016", 10L, 105.0, 405, 9L);

        RouteSummary summary = RouteSummary.from(row, names);

        assertThat(summary.routeShortName()).isEqualTo("99");
        assertThat(summary.routeLongName()).isEqualTo("Mainline");
    }

    @Test
    void handlesEveryObservationOnTime() {
        RouteSummaryRow row = new RouteSummaryRow("505", 4L, 30.0, 90, 4L);

        assertThat(RouteSummary.from(row, RouteNames.none()).onTimePercentage()).isEqualTo(100.0);
    }
}
