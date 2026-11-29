package ca.maajala.transitpulse.feed;

/** The feed could not be downloaded or did not contain valid GTFS-realtime data. */
public class FeedException extends RuntimeException {

    public FeedException(String message) {
        super(message);
    }

    public FeedException(String message, Throwable cause) {
        super(message, cause);
    }
}
