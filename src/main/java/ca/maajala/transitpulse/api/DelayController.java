package ca.maajala.transitpulse.api;

import java.time.Duration;
import java.util.List;

import ca.maajala.transitpulse.delay.DelayService;
import ca.maajala.transitpulse.delay.DelayView;
import ca.maajala.transitpulse.delay.RouteSummary;
import ca.maajala.transitpulse.ingest.IngestResult;
import ca.maajala.transitpulse.ingest.IngestService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API. Time windows are ISO-8601 durations, e.g. {@code PT30M} or {@code PT2H}; default one hour.
 */
@RestController
@RequestMapping("/api")
public class DelayController {

    private final DelayService delayService;
    private final IngestService ingestService;

    public DelayController(DelayService delayService, IngestService ingestService) {
        this.delayService = delayService;
        this.ingestService = ingestService;
    }

    @GetMapping("/routes/summary")
    public List<RouteSummary> routeSummaries(@RequestParam(defaultValue = "PT1H") Duration window) {
        return delayService.routeSummaries(window);
    }

    @GetMapping("/routes/{routeId}/delays")
    public List<DelayView> routeDelays(@PathVariable String routeId,
                                       @RequestParam(defaultValue = "PT1H") Duration window) {
        return delayService.delaysForRoute(routeId, window);
    }

    @GetMapping("/stops/{stopId}/delays")
    public List<DelayView> stopDelays(@PathVariable String stopId,
                                      @RequestParam(defaultValue = "PT1H") Duration window) {
        return delayService.delaysForStop(stopId, window);
    }

    /** Pull the feed right now instead of waiting for the next scheduled poll. */
    @PostMapping("/ingest")
    public IngestResult ingestNow() {
        return ingestService.ingest();
    }
}
