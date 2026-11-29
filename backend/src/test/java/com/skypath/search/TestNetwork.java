package com.skypath.search;

import com.skypath.domain.Airport;
import com.skypath.domain.Flight;
import com.skypath.domain.FlightNetwork;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Small hand-built network for precise rule tests. */
final class TestNetwork {

    static final Map<String, Airport> AIRPORTS = Map.of(
            "JFK", airport("JFK", "US", "America/New_York"),
            "LGA", airport("LGA", "US", "America/New_York"),
            "ORD", airport("ORD", "US", "America/Chicago"),
            "DEN", airport("DEN", "US", "America/Denver"),
            "LAX", airport("LAX", "US", "America/Los_Angeles"),
            "LHR", airport("LHR", "GB", "Europe/London"),
            "CDG", airport("CDG", "FR", "Europe/Paris"),
            "SYD", airport("SYD", "AU", "Australia/Sydney"));

    private final List<Flight> flights = new ArrayList<>();

    private static Airport airport(String code, String country, String zone) {
        return new Airport(code, code + " Airport", code, country, ZoneId.of(zone));
    }

    /** Adds a flight; times are local to the respective airports, exactly like the dataset. */
    TestNetwork flight(String number, String from, String to, String departure, String arrival, int price) {
        Airport origin = AIRPORTS.get(from);
        Airport destination = AIRPORTS.get(to);
        flights.add(new Flight(number, "Test Air", origin, destination,
                LocalDateTime.parse(departure).atZone(origin.timezone()),
                LocalDateTime.parse(arrival).atZone(destination.timezone()),
                BigDecimal.valueOf(price), "A320"));
        return this;
    }

    Flight get(String number) {
        return flights.stream().filter(f -> f.flightNumber().equals(number)).findFirst().orElseThrow();
    }

    FlightNetwork build() {
        return new FlightNetwork(AIRPORTS.values(), flights);
    }
}
