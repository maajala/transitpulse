package ca.maajala.transitpulse.feed;

/** Supplies the raw bytes of a GTFS-realtime feed. */
@FunctionalInterface
public interface FeedSource {

    byte[] fetch();
}
