package com.skypath.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import com.skypath.domain.Flight;
import com.skypath.domain.FlightNetwork;
import org.junit.jupiter.api.Test;

class ItinerarySearchServiceTest {

    private static final LocalDate DAY = LocalDate.of(2024, 3, 15);

    private static List<String> ids(List<Itinerary> results) {
        return results.stream().map(Itinerary::id).toList();
    }

    private static ItinerarySearchService service(TestNetwork network) {
        return new ItinerarySearchService(network.build(), ConnectionRules.DEFAULT);
    }

    @Test
    void findsDirectOneStopAndTwoStopItinerariesSortedByDuration() {
        TestNetwork n = new TestNetwork()
                .flight("D1", "JFK", "LAX", "2024-03-15T08:00", "2024-03-15T11:00", 400) // 6h
                .flight("A1", "JFK", "ORD", "2024-03-15T06:00", "2024-03-15T07:30", 100)
                .flight("A2", "ORD", "LAX", "2024-03-15T08:30", "2024-03-15T11:00", 100) // 8h total
                .flight("B1", "ORD", "DEN", "2024-03-15T08:15", "2024-03-15T09:30", 50)
                .flight("B2", "DEN", "LAX", "2024-03-15T10:30", "2024-03-15T12:00", 50); // 9h total

        List<Itinerary> results = service(n).search("JFK", "LAX", DAY);

        assertThat(ids(results)).containsExactly("D1", "A1-A2", "A1-B1-B2");
        Itinerary twoStop = results.get(2);
        assertThat(twoStop.stops()).isEqualTo(2);
        assertThat(twoStop.totalDuration()).isEqualTo(Duration.ofHours(9));
        assertThat(twoStop.totalPrice()).isEqualByComparingTo("200");
        assertThat(twoStop.layovers()).extracting(l -> l.airport().code()).containsExactly("ORD", "DEN");
        assertThat(twoStop.layovers()).extracting(Layover::duration)
                .containsExactly(Duration.ofMinutes(45), Duration.ofMinutes(60));
    }

    @Test
    void neverReturnsMoreThanTwoStops() {
        TestNetwork n = new TestNetwork()
                .flight("A", "JFK", "ORD", "2024-03-15T06:00", "2024-03-15T07:00", 1)
                .flight("B", "ORD", "DEN", "2024-03-15T08:00", "2024-03-15T09:00", 1)
                .flight("C", "DEN", "LAX", "2024-03-15T10:00", "2024-03-15T11:00", 1)
                .flight("D", "LAX", "SYD", "2024-03-15T13:00", "2024-03-17T06:00", 1);
        assertThat(service(n).search("JFK", "LAX", DAY)).extracting(Itinerary::id).containsExactly("A-B-C");
        assertThat(service(n).search("JFK", "SYD", DAY)).isEmpty();
    }

    @Test
    void doesNotRouteThroughTheSameAirportTwice() {
        TestNetwork n = new TestNetwork()
                .flight("A", "JFK", "ORD", "2024-03-15T06:00", "2024-03-15T07:00", 1)
                .flight("B", "ORD", "JFK", "2024-03-15T08:00", "2024-03-15T11:00", 1)
                .flight("C", "JFK", "LAX", "2024-03-15T12:00", "2024-03-15T15:00", 1);
        assertThat(service(n).search("JFK", "LAX", DAY)).extracting(Itinerary::id).containsExactly("C");
    }

    @Test
    void onlyTheFirstSegmentMustDepartOnTheRequestedDate() {
        TestNetwork n = new TestNetwork()
                .flight("A", "LAX", "JFK", "2024-03-15T22:00", "2024-03-16T06:30", 100)
                .flight("B", "JFK", "LHR", "2024-03-16T08:30", "2024-03-16T20:30", 400)
                .flight("C", "LAX", "JFK", "2024-03-14T22:00", "2024-03-15T06:30", 100);
        assertThat(service(n).search("LAX", "LHR", DAY)).extracting(Itinerary::id).containsExactly("A-B");
        assertThat(service(n).search("LAX", "JFK", DAY)).extracting(Itinerary::id).containsExactly("A");
    }

    @Test
    void departureDateIsInterpretedInTheOriginTimeZone() {
        // 23:30 in Sydney on the 15th is still the 15th for the traveller, even though it is the 15th 12:30Z.
        TestNetwork n = new TestNetwork()
                .flight("S1", "SYD", "LAX", "2024-03-15T23:30", "2024-03-15T19:00", 900)
                .flight("S0", "SYD", "LAX", "2024-03-14T23:30", "2024-03-14T19:00", 900);
        assertThat(service(n).search("SYD", "LAX", DAY)).extracting(Itinerary::id).containsExactly("S1");
    }

    @Test
    void handlesDateLineCrossingWhereArrivalLooksEarlierThanDeparture() {
        // SYD 10:00 (AEDT, UTC+11) -> LAX 06:00 same date (PDT, UTC-7): 14h flight.
        TestNetwork n = new TestNetwork()
                .flight("S1", "SYD", "LAX", "2024-03-15T10:00", "2024-03-15T06:00", 1000);
        Itinerary it = service(n).search("SYD", "LAX", DAY).get(0);
        assertThat(it.totalDuration()).isEqualTo(Duration.ofHours(14));
    }

    @Test
    void tiesOnDurationAreBrokenByPrice() {
        TestNetwork n = new TestNetwork()
                .flight("EXP", "JFK", "LAX", "2024-03-15T08:00", "2024-03-15T11:00", 500)
                .flight("CHP", "JFK", "LAX", "2024-03-15T09:00", "2024-03-15T12:00", 200);
        assertThat(ids(service(n).search("JFK", "LAX", DAY))).containsExactly("CHP", "EXP");
    }

    @Test
    void flagsInternationalLayovers() {
        TestNetwork n = new TestNetwork()
                .flight("A", "JFK", "LHR", "2024-03-15T18:00", "2024-03-16T06:00", 500)
                .flight("B", "LHR", "CDG", "2024-03-16T08:00", "2024-03-16T10:15", 100);
        Itinerary it = service(n).search("JFK", "CDG", DAY).get(0);
        assertThat(it.layovers()).singleElement().satisfies(l -> {
            assertThat(l.international()).isTrue();
            assertThat(l.duration()).isEqualTo(Duration.ofHours(2));
        });
    }

    @Test
    void rejectsUnknownAirportsAndIdenticalEndpoints() {
        ItinerarySearchService service = service(new TestNetwork());
        assertThatThrownBy(() -> service.search("XXX", "LAX", DAY))
                .isInstanceOfSatisfying(SearchException.class, e -> {
                    assertThat(e.reason()).isEqualTo(SearchException.Reason.UNKNOWN_AIRPORT);
                    assertThat(e.field()).isEqualTo("origin");
                });
        assertThatThrownBy(() -> service.search("JFK", "JFK", DAY))
                .isInstanceOfSatisfying(SearchException.class,
                        e -> assertThat(e.reason()).isEqualTo(SearchException.Reason.SAME_ORIGIN_AND_DESTINATION));
    }

    @Test
    void returnsEmptyForADateWithNoFlights() {
        TestNetwork n = new TestNetwork().flight("D1", "JFK", "LAX", "2024-03-15T08:00", "2024-03-15T11:00", 400);
        assertThat(service(n).search("JFK", "LAX", LocalDate.of(2025, 1, 1))).isEmpty();
    }

    private static List<String> numbers(List<Flight> flights) {
        return flights.stream().map(Flight::flightNumber).toList();
    }

    @Test
    void departuresOnReturnsOnlyFlightsOnThatDateSortedByTime() {
        FlightNetwork network = new TestNetwork()
                .flight("LATE", "JFK", "ORD", "2024-03-15T18:00", "2024-03-15T19:30", 1)
                .flight("EARLY", "JFK", "LAX", "2024-03-15T06:00", "2024-03-15T09:00", 1)
                .flight("NEXT", "JFK", "LAX", "2024-03-16T08:00", "2024-03-16T11:00", 1)
                .build();

        assertThat(numbers(network.departuresOn("JFK", DAY))).containsExactly("EARLY", "LATE");
        assertThat(numbers(network.departuresOn("JFK", DAY.plusDays(1)))).containsExactly("NEXT");
    }

    @Test
    void departuresOnDoesNotMixAirports() {
        FlightNetwork network = new TestNetwork()
                .flight("A", "JFK", "ORD", "2024-03-15T08:00", "2024-03-15T09:30", 1)
                .flight("B", "LGA", "ORD", "2024-03-15T08:00", "2024-03-15T09:30", 1)
                .build();

        assertThat(numbers(network.departuresOn("JFK", DAY))).containsExactly("A");
        assertThat(numbers(network.departuresOn("LGA", DAY))).containsExactly("B");
    }

    @Test
    void departuresOnIsEmptyForUnknownAirportOrDateWithNoFlights() {
        FlightNetwork network = new TestNetwork()
                .flight("A", "JFK", "ORD", "2024-03-15T08:00", "2024-03-15T09:30", 1)
                .build();

        assertThat(network.departuresOn("XXX", DAY)).isEmpty();
        assertThat(network.departuresOn("JFK", DAY.plusDays(1))).isEmpty();
        assertThat(network.departuresOn("LAX", DAY)).isEmpty();
    }

    @Test
    void departuresOnGroupsByLocalDateAtOriginNotUtc() {
        // 22:00 in New York is 02:00 UTC on the 16th, but the ticket date is the 15th.
        FlightNetwork network = new TestNetwork()
                .flight("NY", "JFK", "ORD", "2024-03-15T22:00", "2024-03-15T23:30", 1)
                .flight("LA", "LAX", "DEN", "2024-03-15T20:00", "2024-03-15T23:00", 1)
                .build();

        assertThat(numbers(network.departuresOn("JFK", DAY))).containsExactly("NY");
        assertThat(network.departuresOn("JFK", DAY.plusDays(1))).isEmpty();
        assertThat(numbers(network.departuresOn("LAX", DAY))).containsExactly("LA");
        assertThat(network.departuresOn("LAX", DAY.plusDays(1))).isEmpty();
    }

    @Test
    void searchOnlyStartsFromFlightsOnTheRequestedDate() {
        TestNetwork n = new TestNetwork()
                .flight("TODAY", "JFK", "LAX", "2024-03-15T08:00", "2024-03-15T11:00", 1)
                .flight("TOMORROW", "JFK", "LAX", "2024-03-16T08:00", "2024-03-16T11:00", 1);

        assertThat(ids(service(n).search("JFK", "LAX", DAY))).containsExactly("TODAY");
        assertThat(ids(service(n).search("JFK", "LAX", DAY.plusDays(1)))).containsExactly("TOMORROW");
        assertThat(service(n).search("JFK", "LAX", DAY.plusDays(2))).isEmpty();
    }

    @Test
    void connectionsMayCrossMidnightWhileOnlyTheFirstLegIsDateFiltered() {
        TestNetwork n = new TestNetwork()
                .flight("A", "JFK", "ORD", "2024-03-15T23:00", "2024-03-16T00:30", 1)
                .flight("B", "ORD", "LAX", "2024-03-16T01:30", "2024-03-16T03:00", 1);

        assertThat(ids(service(n).search("JFK", "LAX", DAY))).containsExactly("A-B");
        assertThat(service(n).search("JFK", "LAX", DAY.plusDays(1))).isEmpty();
    }

    @Test
    void domesticTripNeverRoutesThroughAnotherCountry() {
        TestNetwork n = new TestNetwork()
                .flight("D1", "JFK", "ORD", "2024-03-15T06:00", "2024-03-15T07:30", 1)
                .flight("D2", "ORD", "LAX", "2024-03-15T09:30", "2024-03-15T12:00", 1)   // all-US route
                .flight("F1", "JFK", "LHR", "2024-03-15T06:00", "2024-03-15T18:00", 1)
                .flight("F2", "LHR", "LAX", "2024-03-15T21:00", "2024-03-15T23:30", 1);  // via London
        assertThat(ids(service(n).search("JFK", "LAX", DAY))).containsExactly("D1-D2");
    }

    @Test
    void internationalTripMayStillConnectThroughAThirdCountry() {
        TestNetwork n = new TestNetwork()
                .flight("F1", "JFK", "LHR", "2024-03-15T06:00", "2024-03-15T18:00", 1)
                .flight("F2", "LHR", "CDG", "2024-03-15T20:00", "2024-03-15T22:00", 1);
        assertThat(ids(service(n).search("JFK", "CDG", DAY))).containsExactly("F1-F2");
    }
}
