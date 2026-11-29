package ca.maajala.transitpulse.config;

import java.time.Duration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where the GTFS-realtime TripUpdates feed lives and how often to poll it.
 * Bound from the {@code transitpulse.feed.*} properties.
 *
 * @param location        a Spring resource location: {@code classpath:}, {@code file:} or {@code https:}
 * @param pollInterval    time between polls when polling is enabled
 * @param pollingEnabled  whether the scheduler polls the feed automatically
 */
@Validated
@ConfigurationProperties(prefix = "transitpulse.feed")
public record FeedProperties(
        @NotBlank String location,
        @NotNull Duration pollInterval,
        boolean pollingEnabled) {
}
