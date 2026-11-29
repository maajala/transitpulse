package ca.maajala.transitpulse.feed;

import java.io.IOException;
import java.io.InputStream;

import ca.maajala.transitpulse.config.FeedProperties;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Reads the feed from any Spring resource location, so the same code handles the bundled
 * sample ({@code classpath:}), a saved file ({@code file:}) and a live agency URL ({@code https:}).
 */
@Component
public class ResourceFeedSource implements FeedSource {

    private final ResourceLoader resourceLoader;
    private final String location;

    public ResourceFeedSource(ResourceLoader resourceLoader, FeedProperties properties) {
        this.resourceLoader = resourceLoader;
        this.location = properties.location();
    }

    @Override
    public byte[] fetch() {
        Resource resource = resourceLoader.getResource(location);
        try (InputStream in = resource.getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new FeedException("Could not read feed from " + location, e);
        }
    }
}
