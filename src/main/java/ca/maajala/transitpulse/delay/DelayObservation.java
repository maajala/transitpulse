package ca.maajala.transitpulse.delay;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The latest delay prediction for one trip at one stop on one service day. Rows are written by
 * {@link DelayObservationWriter}, which updates them in place as newer snapshots arrive.
 */
@Entity
@Table(name = "delay_observation")
public class DelayObservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "route_id", nullable = false)
    private String routeId;

    @Column(name = "trip_id", nullable = false)
    private String tripId;

    @Column(name = "stop_id", nullable = false)
    private String stopId;

    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;

    @Column(name = "delay_seconds", nullable = false)
    private int delaySeconds;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    protected DelayObservation() {
        // for JPA
    }

    public DelayObservation(String routeId, String tripId, String stopId, LocalDate serviceDate,
                            int delaySeconds, Instant observedAt) {
        this.routeId = routeId;
        this.tripId = tripId;
        this.stopId = stopId;
        this.serviceDate = serviceDate;
        this.delaySeconds = delaySeconds;
        this.observedAt = observedAt;
    }

    public Long getId() {
        return id;
    }

    public String getRouteId() {
        return routeId;
    }

    public String getTripId() {
        return tripId;
    }

    public String getStopId() {
        return stopId;
    }

    public LocalDate getServiceDate() {
        return serviceDate;
    }

    public int getDelaySeconds() {
        return delaySeconds;
    }

    public Instant getObservedAt() {
        return observedAt;
    }
}
