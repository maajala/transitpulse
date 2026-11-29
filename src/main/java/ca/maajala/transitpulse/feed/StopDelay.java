package ca.maajala.transitpulse.feed;

import java.time.LocalDate;

/**
 * One delay prediction for a trip at a stop, as reported by the feed.
 * A positive delay means the vehicle is running late; negative means early.
 *
 * @param serviceDate the day the trip runs (from the feed's start_date, or the feed's local date)
 */
public record StopDelay(String routeId, String tripId, String stopId, LocalDate serviceDate, int delaySeconds) {
}
