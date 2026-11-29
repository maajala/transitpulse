package ca.maajala.transitpulse.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ca.maajala.transitpulse.delay.DelayService;
import ca.maajala.transitpulse.delay.DelayView;
import ca.maajala.transitpulse.delay.Punctuality;
import ca.maajala.transitpulse.delay.RouteSummary;
import ca.maajala.transitpulse.feed.FeedException;
import ca.maajala.transitpulse.ingest.IngestResult;
import ca.maajala.transitpulse.ingest.IngestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DelayController.class)
class DelayControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DelayService delayService;

    @MockitoBean
    private IngestService ingestService;

    @Test
    void returnsRouteSummariesForDefaultOneHourWindow() throws Exception {
        given(delayService.routeSummaries(Duration.ofHours(1)))
                .willReturn(List.of(new RouteSummary("3016", "99", "Mainline", 12, 389, 592, 16.7)));

        mvc.perform(get("/api/routes/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].routeId").value("3016"))
                .andExpect(jsonPath("$[0].routeShortName").value("99"))
                .andExpect(jsonPath("$[0].routeLongName").value("Mainline"))
                .andExpect(jsonPath("$[0].averageDelaySeconds").value(389))
                .andExpect(jsonPath("$[0].onTimePercentage").value(16.7));
    }

    @Test
    void returnsDelaysForARouteWithCustomWindow() throws Exception {
        DelayView view = new DelayView("504", null, null, "504-trip-1", "504001", 420, Punctuality.LATE,
                Instant.parse("2026-11-28T17:30:00Z"));
        given(delayService.delaysForRoute("504", Duration.ofMinutes(30))).willReturn(List.of(view));

        mvc.perform(get("/api/routes/504/delays").param("window", "PT30M"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stopId").value("504001"))
                .andExpect(jsonPath("$[0].punctuality").value("LATE"));
    }

    @Test
    void rejectsWindowThatIsNotADuration() throws Exception {
        mvc.perform(get("/api/stops/504001/delays").param("window", "yesterday"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void rejectsWindowOutsideAllowedRange() throws Exception {
        given(delayService.routeSummaries(eq(Duration.ofDays(8))))
                .willThrow(new IllegalArgumentException("window must be between PT1M and PT168H, got PT192H"));

        mvc.perform(get("/api/routes/summary").param("window", "P8D"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("window must be between PT1M and PT168H, got PT192H"));
    }

    @Test
    void manualIngestReturnsResult() throws Exception {
        given(ingestService.ingest())
                .willReturn(new IngestResult(Instant.parse("2026-11-28T17:30:00Z"), 73, 3, false));

        mvc.perform(post("/api/ingest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stored").value(73))
                .andExpect(jsonPath("$.duplicate").value(false));
    }

    @Test
    void reportsFeedProblemsAsBadGateway() throws Exception {
        given(ingestService.ingest()).willThrow(new FeedException("Could not read feed from https://example.com"));

        mvc.perform(post("/api/ingest"))
                .andExpect(status().isBadGateway());
    }

    @Test
    void returnsEmptyListWhenStopHasNoRecentDelays() throws Exception {
        given(delayService.delaysForStop(eq("999"), any())).willReturn(List.of());

        mvc.perform(get("/api/stops/999/delays"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void allowsTheDashboardOriginToCallTheApi() throws Exception {
        mvc.perform(options("/api/routes/summary")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void rejectsOtherOrigins() throws Exception {
        mvc.perform(options("/api/routes/summary")
                        .header("Origin", "https://evil.example.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
