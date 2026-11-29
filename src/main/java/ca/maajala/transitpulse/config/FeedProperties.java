package ca.maajala.transitpulse.config;

import java.net.URI;
import java.time.Duration;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where the GTFS-realtime TripUpdates feed lives and how often to poll it.
 * Bound from the {@code transitpulse.feed.*} properties.
 */
@Validated
@ConfigurationProperties(prefix = "transitpulse.feed")
public record FeedProperties(
        @NotNull URI url,
        @NotNull Duration pollInterval,
        boolean pollingEnabled) {
}
