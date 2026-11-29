package ca.maajala.transitpulse.delay;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RouteSummaryTest {

    @Test
    void roundsAverageAndOnTimePercentage() {
        RouteSummaryRow row = new RouteSummaryRow("504", 12L, 191.6, 349, 10L);

        RouteSummary summary = RouteSummary.from(row);

        assertThat(summary.averageDelaySeconds()).isEqualTo(192);
        assertThat(summary.maxDelaySeconds()).isEqualTo(349);
        assertThat(summary.onTimePercentage()).isEqualTo(83.3);
    }

    @Test
    void handlesEveryObservationOnTime() {
        RouteSummaryRow row = new RouteSummaryRow("505", 4L, 30.0, 90, 4L);

        assertThat(RouteSummary.from(row).onTimePercentage()).isEqualTo(100.0);
    }
}
