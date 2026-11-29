package com.skypath.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skypath.data.FlightDataLoader;
import com.skypath.domain.Flight;
import java.io.FileInputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The six scenarios from the assignment, run against the real dataset. */
class DatasetScenarioTest {

    private static final LocalDate DAY = LocalDate.of(2024, 3, 15);
    private static ItinerarySearchService service;

    @BeforeAll
    static void loadDataset() throws IOException {
        try (FileInputStream in = new FileInputStream("../flights.json")) {
            service = new ItinerarySearchService(new FlightDataLoader().load(in).network(), ConnectionRules.DEFAULT);
        }
    }

    /** Properties every returned itinerary must satisfy regardless of route. */
    private static void assertAllValid(List<Itinerary> results, String origin, String destination) {
        assertThat(results).isSortedAccordingTo(ItinerarySearchService.RESULT_ORDER);
        for (Itinerary it : results) {
            List<Flight> s = it.segments();
            assertThat(s).hasSizeBetween(1, 3);
            assertThat(s.get(0).origin().code()).isEqualTo(origin);
            assertThat(s.get(0).localDepartureDate()).isEqualTo(DAY);
            assertThat(s.get(s.size() - 1).destination().code()).isEqualTo(destination);
            for (int i = 1; i < s.size(); i++) {
                assertThat(ConnectionRules.DEFAULT.canConnect(s.get(i - 1), s.get(i))).isTrue();
            }
            assertThat(it.totalDuration()).isPositive();
        }
    }

    @Test
    void case1_jfkToLaxHasDirectAndMultiStopOptions() {
        List<Itinerary> results = service.search("JFK", "LAX", DAY);
        assertAllValid(results, "JFK", "LAX");
        assertThat(results).anyMatch(it -> it.stops() == 0);
        assertThat(results).anyMatch(it -> it.stops() > 0);
        // The JKF typo flight (SP995) must not leak into results.
        assertThat(results).noneMatch(it -> it.id().contains("SP995"));
    }

    @Test
    void case2_sfoToNrtAppliesInternationalMinimum() {
        List<Itinerary> results = service.search("SFO", "NRT", DAY);
        assertAllValid(results, "SFO", "NRT");
        assertThat(results).isNotEmpty();
        results.stream().flatMap(it -> it.layovers().stream()).filter(Layover::international)
                .forEach(l -> assertThat(l.duration()).isGreaterThanOrEqualTo(Duration.ofMinutes(90)));
    }

    @Test
    void case3_bosToSeaRequiresConnections() {
        List<Itinerary> results = service.search("BOS", "SEA", DAY);
        assertAllValid(results, "BOS", "SEA");
        assertThat(results).isNotEmpty().allMatch(it -> it.stops() >= 1);
    }

    @Test
    void case4_sameOriginAndDestinationIsRejected() {
        assertThatThrownBy(() -> service.search("JFK", "JFK", DAY)).isInstanceOf(SearchException.class);
    }

    @Test
    void case5_unknownAirportIsRejected() {
        assertThatThrownBy(() -> service.search("XXX", "LAX", DAY)).isInstanceOf(SearchException.class);
    }

    @Test
    void case6_sydToLaxCrossesTheDateLine() {
        List<Itinerary> results = service.search("SYD", "LAX", DAY);
        assertAllValid(results, "SYD", "LAX");
        assertThat(results).isNotEmpty();
        Itinerary direct = results.stream().filter(it -> it.stops() == 0).findFirst().orElseThrow();
        Flight f = direct.segments().get(0);
        // Local arrival clock reads earlier than local departure, but real duration is positive.
        assertThat(f.arrival().toLocalDateTime()).isBefore(f.departure().toLocalDateTime());
        assertThat(direct.totalDuration()).isBetween(Duration.ofHours(10), Duration.ofHours(16));
    }
}
