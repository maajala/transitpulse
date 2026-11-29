package ca.maajala.transitpulse.delay;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DelayObservationRepository extends JpaRepository<DelayObservation, Long> {

    List<DelayObservation> findByRouteIdAndObservedAtGreaterThanEqualOrderByObservedAtDescDelaySecondsDesc(
            String routeId, Instant since, Pageable page);

    List<DelayObservation> findByStopIdAndObservedAtGreaterThanEqualOrderByObservedAtDescDelaySecondsDesc(
            String stopId, Instant since, Pageable page);

    /**
     * Per-route delay stats since a point in time, worst average delay first.
     * The on-time window bounds are passed in so they live in one place ({@link Punctuality}).
     */
    @Query("""
            select new ca.maajala.transitpulse.delay.RouteSummaryRow(
                d.routeId,
                count(d),
                avg(d.delaySeconds),
                max(d.delaySeconds),
                sum(case when d.delaySeconds between :minDelay and :maxDelay then 1L else 0L end))
            from DelayObservation d
            where d.observedAt >= :since
            group by d.routeId
            order by avg(d.delaySeconds) desc
            """)
    List<RouteSummaryRow> summarizeRoutesSince(
            @Param("since") Instant since,
            @Param("minDelay") int minDelay,
            @Param("maxDelay") int maxDelay);
}
