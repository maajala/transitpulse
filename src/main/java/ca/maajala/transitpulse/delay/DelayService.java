package ca.maajala.transitpulse.delay;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read side: answers "how late is this route / stop?" over a recent time window. */
@Service
@Transactional(readOnly = true)
public class DelayService {

    static final Duration MIN_WINDOW = Duration.ofMinutes(1);
    static final Duration MAX_WINDOW = Duration.ofDays(1);
    static final int MAX_RESULTS = 500;

    private final DelayObservationRepository repository;
    private final RouteNames routeNames;
    private final Clock clock;

    public DelayService(DelayObservationRepository repository, RouteNames routeNames, Clock clock) {
        this.repository = repository;
        this.routeNames = routeNames;
        this.clock = clock;
    }

    public List<DelayView> delaysForRoute(String routeId, Duration window) {
        return repository
                .findByRouteIdAndObservedAtGreaterThanEqualOrderByObservedAtDescDelaySecondsDesc(
                        routeId, since(window), PageRequest.of(0, MAX_RESULTS))
                .stream()
                .map(o -> DelayView.from(o, routeNames))
                .toList();
    }

    public List<DelayView> delaysForStop(String stopId, Duration window) {
        return repository
                .findByStopIdAndObservedAtGreaterThanEqualOrderByObservedAtDescDelaySecondsDesc(
                        stopId, since(window), PageRequest.of(0, MAX_RESULTS))
                .stream()
                .map(o -> DelayView.from(o, routeNames))
                .toList();
    }

    public List<RouteSummary> routeSummaries(Duration window) {
        return repository
                .summarizeRoutesSince(since(window), -Punctuality.MAX_EARLY_SECONDS, Punctuality.MAX_LATE_SECONDS)
                .stream()
                .map(row -> RouteSummary.from(row, routeNames))
                .toList();
    }

    private Instant since(Duration window) {
        if (window.compareTo(MIN_WINDOW) < 0 || window.compareTo(MAX_WINDOW) > 0) {
            throw new IllegalArgumentException(
                    "window must be between " + MIN_WINDOW + " and " + MAX_WINDOW + ", got " + window);
        }
        return clock.instant().minus(window);
    }
}
