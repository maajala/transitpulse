package ca.maajala.transitpulse.delay;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.core.io.Resource;

/**
 * Rider-facing names for feed route ids, e.g. {@code 3016 -> "99", "Mainline"}.
 *
 * <p>Read from a small CSV ({@code route_id,short_name,long_name}, {@code #} lines are comments).
 * Routes missing from the file simply have no name, and the API falls back to the raw id.
 */
public class RouteNames {

    public record Name(String shortName, String longName) {
    }

    private final Map<String, Name> names;

    RouteNames(Map<String, Name> names) {
        this.names = Map.copyOf(names);
    }

    public static RouteNames none() {
        return new RouteNames(Map.of());
    }

    public static RouteNames fromCsv(Resource resource) {
        Map<String, Name> names = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            boolean header = true;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.strip();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (header) {
                    header = false; // route_id,short_name,long_name
                    continue;
                }
                String[] cols = trimmed.split(",", 3);
                if (cols.length == 3 && !cols[0].isBlank()) {
                    names.put(cols[0].strip(), new Name(cols[1].strip(), cols[2].strip()));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read route names from " + resource, e);
        }
        return new RouteNames(names);
    }

    public Optional<Name> lookup(String routeId) {
        return Optional.ofNullable(names.get(routeId));
    }

    public int size() {
        return names.size();
    }
}
