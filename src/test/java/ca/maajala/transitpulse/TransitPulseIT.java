package ca.maajala.transitpulse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end: real Postgres in Docker, real Flyway migration, the bundled sample feed,
 * and the HTTP API. Expected numbers come from scripts/make_sample_feed.py.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TransitPulseIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    /** Pin "now" to 15 minutes after the sample snapshot so time windows are predictable. */
    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-11-28T17:45:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mvc;

    @Test
    @Order(1)
    void ingestsSampleFeed() throws Exception {
        mvc.perform(post("/api/ingest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stored").value(73))
                .andExpect(jsonPath("$.skipped").value(3))
                .andExpect(jsonPath("$.duplicate").value(false));
    }

    @Test
    @Order(2)
    void ingestingSameSnapshotAgainStoresNothing() throws Exception {
        mvc.perform(post("/api/ingest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stored").value(0))
                .andExpect(jsonPath("$.duplicate").value(true));
    }

    @Test
    @Order(3)
    void summarizesRoutesWorstFirst() throws Exception {
        mvc.perform(get("/api/routes/summary").param("window", "PT1H"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].routeId").value("36"))
                .andExpect(jsonPath("$[0].observations").value(12))
                .andExpect(jsonPath("$[0].averageDelaySeconds").value(389))
                .andExpect(jsonPath("$[0].maxDelaySeconds").value(592))
                .andExpect(jsonPath("$[0].onTimePercentage").value(16.7))
                .andExpect(jsonPath("$[5].routeId").value("29"));
    }

    @Test
    @Order(4)
    void returnsDelaysForOneRoute() throws Exception {
        mvc.perform(get("/api/routes/501/delays").param("window", "PT1H"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(13))
                .andExpect(jsonPath("$[0].routeId").value("501"));
    }

    @Test
    @Order(5)
    void excludesObservationsOlderThanTheWindow() throws Exception {
        // The snapshot is 15 minutes old, so a 5-minute window should find nothing.
        mvc.perform(get("/api/routes/summary").param("window", "PT5M"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
