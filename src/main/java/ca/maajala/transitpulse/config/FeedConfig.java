package ca.maajala.transitpulse.config;

import ca.maajala.transitpulse.feed.TripUpdateParser;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeedConfig {

    @Bean
    public TripUpdateParser tripUpdateParser(FeedProperties properties) {
        return new TripUpdateParser(properties.timeZone());
    }
}
