package ca.maajala.transitpulse.feed;

/**
 * One delay prediction for a trip at a stop, as reported by the feed.
 * A positive delay means the vehicle is running late; negative means early.
 */
public record StopDelay(String routeId, String tripId, String stopId, int delaySeconds) {
}
