package ca.maajala.transitpulse.delay;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PunctualityTest {

    @ParameterizedTest(name = "{0}s -> {1}")
    @CsvSource({
            "-61, EARLY",
            "-60, ON_TIME",   // exactly 1 minute early still counts as on time
            "0,   ON_TIME",
            "300, ON_TIME",   // exactly 5 minutes late still counts as on time
            "301, LATE",
            "900, LATE"
    })
    void classifiesDelayAgainstOnTimeWindow(int delaySeconds, Punctuality expected) {
        assertThat(Punctuality.of(delaySeconds)).isEqualTo(expected);
    }
}
