package ca.maajala.transitpulse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import ca.maajala.transitpulse.delay.DelayObservationWriter;
import ca.maajala.transitpulse.feed.StopDelay;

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
import org.springframework.jdbc.core.JdbcTemplate;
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

    @Autowired
    private DelayObservationWriter writer;

    @Autowired
    private JdbcTemplate jdbc;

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

    @Test
    @Order(6)
    void newerPredictionUpdatesTheSameTripStopAndDayInsteadOfAddingARow() {
        LocalDate day = LocalDate.of(2026, 11, 28);
        StopDelay later = new StopDelay("36", "36-trip-1", "36001", day, 120);
        StopDelay stale = new StopDelay("36", "36-trip-1", "36001", day, 999);

        writer.upsert(List.of(later), Instant.parse("2026-11-28T17:35:00Z"));
        writer.upsert(List.of(stale), Instant.parse("2026-11-28T17:31:00Z")); // older snapshot arriving late

        List<Integer> delays = jdbc.queryForList(
                "SELECT delay_seconds FROM delay_observation WHERE trip_id = ? AND stop_id = ? AND service_date = ?",
                Integer.class, "36-trip-1", "36001", java.sql.Date.valueOf(day));
        assertThat(delays).containsExactly(120);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM delay_observation", Integer.class)).isEqualTo(73);
    }

    @Test
    @Order(7)
    void retentionCleanupRemovesOldRows() {
        int removed = writer.deleteObservedBefore(Instant.parse("2026-11-28T17:32:00Z"));

        assertThat(removed).isEqualTo(72); // everything except the row updated at 17:35
        assertThat(jdbc.queryForObject("SELECT count(*) FROM delay_observation", Integer.class)).isEqualTo(1);
        // The sample snapshot's ingest record (ingested at the fixed clock, 17:45) is newer than the cutoff.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ingest_run", Integer.class)).isEqualTo(1);
    }
}
