package ca.maajala.transitpulse.config;

import ca.maajala.transitpulse.delay.RouteNames;
import ca.maajala.transitpulse.feed.TripUpdateParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

@Configuration
public class FeedConfig {

    private static final Logger log = LoggerFactory.getLogger(FeedConfig.class);

    @Bean
    public TripUpdateParser tripUpdateParser(FeedProperties properties) {
        return new TripUpdateParser(properties.timeZone());
    }

    /** Loads route names if a file is configured and exists; otherwise routes are shown by id. */
    @Bean
    public RouteNames routeNames(FeedProperties properties, ResourceLoader resourceLoader) {
        String location = properties.routeNames();
        if (location == null || location.isBlank()) {
            return RouteNames.none();
        }
        Resource resource = resourceLoader.getResource(location);
        if (!resource.exists()) {
            log.warn("Route names file {} not found; showing raw route ids", location);
            return RouteNames.none();
        }
        RouteNames names = RouteNames.fromCsv(resource);
        log.info("Loaded {} route names from {}", names.size(), location);
        return names;
    }
}
