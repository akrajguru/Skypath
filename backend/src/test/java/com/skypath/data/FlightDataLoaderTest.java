package com.skypath.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.skypath.domain.Flight;
import com.skypath.domain.FlightNetwork;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class FlightDataLoaderTest {

    private static final String AIRPORTS = """
            "airports": [
              {"code": "JFK", "name": "JFK", "city": "New York", "country": "US", "timezone": "America/New_York"},
              {"code": "LAX", "name": "LAX", "city": "Los Angeles", "country": "US", "timezone": "America/Los_Angeles"}
            ]
            """;

    private FlightDataLoader.LoadResult load(String flightsJson) {
        String json = "{" + AIRPORTS + ", \"flights\": [" + flightsJson + "]}";
        return new FlightDataLoader().load(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static String flight(String number, String origin, String dest, String dep, String arr, String price) {
        return """
                {"flightNumber": "%s", "airline": "SkyPath", "origin": "%s", "destination": "%s",
                 "departureTime": "%s", "arrivalTime": "%s", "price": %s, "aircraft": "A320"}
                """.formatted(number, origin, dest, dep, arr, price);
    }

    @Test
    void convertsLocalTimesUsingAirportTimeZones() {
        FlightNetwork network = load(flight("SP1", "JFK", "LAX", "2024-03-15T08:30:00", "2024-03-15T11:45:00", "299.00"))
                .network();

        Flight f = network.departuresFrom("JFK").get(0);
        // 08:30 EDT -> 11:45 PDT is 6h15m of real flying time, not 3h15m.
        assertThat(f.duration()).isEqualTo(Duration.ofMinutes(375));
        assertThat(f.price()).isEqualByComparingTo("299.00");
    }

    @Test
    void acceptsPricesEncodedAsStrings() {
        FlightNetwork network = load(flight("SP1", "JFK", "LAX", "2024-03-15T08:30:00", "2024-03-15T11:45:00", "\"289.00\""))
                .network();
        assertThat(network.departuresFrom("JFK").get(0).price()).isEqualByComparingTo("289.00");
    }

    @Test
    void skipsFlightsWithUnknownAirportsAndKeepsTheRest() {
        FlightDataLoader.LoadResult result = load(String.join(",",
                flight("SP1", "JKF", "LAX", "2024-03-15T08:30:00", "2024-03-15T11:45:00", "289"),
                flight("SP2", "JFK", "LAX", "2024-03-15T09:30:00", "2024-03-15T12:45:00", "299")));

        assertThat(result.network().flightCount()).isEqualTo(1);
        assertThat(result.warnings()).singleElement().asString().contains("SP1").contains("JKF");
    }

    @Test
    void skipsFlightsThatArriveBeforeTheyDepartInRealTime() {
        // 08:30 EDT (12:30Z) departure, 05:00 PDT (12:00Z) arrival = before departure in UTC: corrupt record.
        FlightDataLoader.LoadResult result = load(
                flight("SP1", "JFK", "LAX", "2024-03-15T08:30:00", "2024-03-15T05:00:00", "100"));
        assertThat(result.network().flightCount()).isZero();
        assertThat(result.warnings()).hasSize(1);
    }

    @Test
    void skipsMalformedTimestampsAndPrices() {
        FlightDataLoader.LoadResult result = load(String.join(",",
                flight("SP1", "JFK", "LAX", "not-a-time", "2024-03-15T11:45:00", "100"),
                flight("SP2", "JFK", "LAX", "2024-03-15T08:30:00", "2024-03-15T11:45:00", "\"cheap\""),
                flight("SP3", "JFK", "LAX", "2024-03-15T08:30:00", "2024-03-15T11:45:00", "-5")));
        assertThat(result.network().flightCount()).isZero();
        assertThat(result.warnings()).hasSize(3);
    }

    @Test
    void parsePriceRejectsUnsupportedTypes() {
        assertThatThrownBy(() -> FlightDataLoader.parsePrice(JsonNodeFactory.instance.booleanNode(true)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(FlightDataLoader.parsePrice(JsonNodeFactory.instance.textNode(" 99 ")))
                .isEqualTo(new BigDecimal("99.00"));
    }

    @Test
    void loadsTheRealDataset() throws IOException {
        try (FileInputStream in = new FileInputStream("../flights.json")) {
            FlightDataLoader.LoadResult result = new FlightDataLoader().load(in);
            assertThat(result.network().airports()).hasSize(25);
            // Only SP995 (origin "JKF") is unusable; string prices are recovered.
            assertThat(result.warnings()).singleElement().asString().contains("SP995");
            assertThat(result.network().flightCount()).isEqualTo(302);
        }
    }
}
