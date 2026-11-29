package com.skypath.data;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skypath.domain.Airport;
import com.skypath.domain.Flight;
import com.skypath.domain.FlightNetwork;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Parses the raw {@code flights.json} dataset into a {@link FlightNetwork}.
 *
 * <p>The dataset is treated as untrusted input: a bad record is logged and skipped rather than
 * failing startup, so one typo in the schedule does not take the whole service down. Known quirks
 * this handles:
 * <ul>
 *   <li>prices encoded as strings ({@code "289.00"}) instead of numbers;</li>
 *   <li>flights referencing an airport code that is not in the airports list (e.g. {@code JKF});</li>
 *   <li>unparseable timestamps, unknown time zones, missing fields, negative prices;</li>
 *   <li>flights whose arrival instant is not after departure once time zones are applied;</li>
 *   <li>duplicate flight numbers or airport codes (first one wins).</li>
 * </ul>
 */
public class FlightDataLoader {

    private static final Logger log = LoggerFactory.getLogger(FlightDataLoader.class);

    private final ObjectMapper mapper;

    public FlightDataLoader() {
        this.mapper = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public LoadResult load(InputStream json) {
        JsonNode root;
        try {
            root = mapper.readTree(json);
        } catch (IOException e) {
            throw new UncheckedIOException("flights dataset is not valid JSON", e);
        }
        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("flights dataset must be a JSON object");
        }

        List<String> warnings = new ArrayList<>();
        Map<String, Airport> airports = parseAirports(root.path("airports"), warnings);
        List<Flight> flights = parseFlights(root.path("flights"), airports, warnings);

        warnings.forEach(w -> log.warn("Skipping dataset record: {}", w));
        log.info("Loaded {} airports and {} flights ({} records skipped)",
                airports.size(), flights.size(), warnings.size());

        return new LoadResult(new FlightNetwork(airports.values(), flights), List.copyOf(warnings));
    }

    private Map<String, Airport> parseAirports(JsonNode nodes, List<String> warnings) {
        Map<String, Airport> airports = new HashMap<>();
        for (JsonNode node : nodes) {
            String code = normaliseCode(text(node, "code"));
            try {
                if (code == null) {
                    throw new IllegalArgumentException("missing or malformed code");
                }
                if (airports.containsKey(code)) {
                    throw new IllegalArgumentException("duplicate airport code");
                }
                String country = require(node, "country").toUpperCase(Locale.ROOT);
                ZoneId zone = ZoneId.of(require(node, "timezone"));
                airports.put(code, new Airport(code, require(node, "name"), require(node, "city"), country, zone));
            } catch (IllegalArgumentException | DateTimeException e) {
                warnings.add("airport " + node + ": " + e.getMessage());
            }
        }
        return airports;
    }

    private List<Flight> parseFlights(JsonNode nodes, Map<String, Airport> airports, List<String> warnings) {
        List<Flight> flights = new ArrayList<>();
        Set<String> seenFlightNumbers = new HashSet<>();
        for (JsonNode node : nodes) {
            String flightNumber = text(node, "flightNumber");
            try {
                if (flightNumber == null || flightNumber.isBlank()) {
                    throw new IllegalArgumentException("missing flightNumber");
                }
                Airport origin = resolveAirport(airports, text(node, "origin"), "origin");
                Airport destination = resolveAirport(airports, text(node, "destination"), "destination");
                if (origin.equals(destination)) {
                    throw new IllegalArgumentException("origin and destination are the same airport");
                }
                // Times are local wall-clock times at the respective airport.
                ZonedDateTime departure = LocalDateTime.parse(require(node, "departureTime")).atZone(origin.timezone());
                ZonedDateTime arrival = LocalDateTime.parse(require(node, "arrivalTime")).atZone(destination.timezone());
                if (!arrival.toInstant().isAfter(departure.toInstant())) {
                    throw new IllegalArgumentException("arrival is not after departure once time zones are applied");
                }
                BigDecimal price = parsePrice(node.get("price"));
                if (!seenFlightNumbers.add(flightNumber + "@" + departure.toInstant())) {
                    throw new IllegalArgumentException("duplicate flight");
                }
                flights.add(new Flight(
                        flightNumber,
                        textOrDefault(node, "airline", "Unknown airline"),
                        origin,
                        destination,
                        departure,
                        arrival,
                        price,
                        textOrDefault(node, "aircraft", "")));
            } catch (IllegalArgumentException | DateTimeException e) {
                warnings.add("flight " + (flightNumber == null ? node.toString() : flightNumber) + ": " + e.getMessage());
            }
        }
        return flights;
    }

    private static Airport resolveAirport(Map<String, Airport> airports, String rawCode, String field) {
        String code = normaliseCode(rawCode);
        Airport airport = code == null ? null : airports.get(code);
        if (airport == null) {
            throw new IllegalArgumentException("unknown " + field + " airport '" + rawCode + "'");
        }
        return airport;
    }

    /** Accepts numeric prices and numeric strings ("289.00"); rejects anything else or negatives. */
    static BigDecimal parsePrice(JsonNode node) {
        if (node == null || node.isNull()) {
            throw new IllegalArgumentException("missing price");
        }
        BigDecimal price;
        if (node.isNumber()) {
            price = node.decimalValue();
        } else if (node.isTextual()) {
            try {
                price = new BigDecimal(node.asText().trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("price '" + node.asText() + "' is not a number");
            }
        } else {
            throw new IllegalArgumentException("price has unsupported type " + node.getNodeType());
        }
        if (price.signum() < 0) {
            throw new IllegalArgumentException("price is negative");
        }
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    private static String normaliseCode(String code) {
        if (code == null) {
            return null;
        }
        String upper = code.trim().toUpperCase(Locale.ROOT);
        return upper.matches("[A-Z]{3}") ? upper : null;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static String textOrDefault(JsonNode node, String field, String fallback) {
        String value = text(node, field);
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String require(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("missing " + field);
        }
        return value;
    }

    /** The loaded network plus a human-readable description of every record that was skipped. */
    public record LoadResult(FlightNetwork network, List<String> warnings) {
    }
}
