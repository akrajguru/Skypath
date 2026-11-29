package com.skypath.search;

import com.skypath.domain.Flight;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * An ordered chain of flights from the searched origin to the searched destination. Derived values
 * (layovers, totals) are computed once on construction because the itinerary is immutable.
 */
public record Itinerary(List<Flight> segments, List<Layover> layovers, Duration totalDuration, BigDecimal totalPrice) {

    public static Itinerary of(List<Flight> segments, ConnectionRules rules) {
        if (segments.isEmpty()) {
            throw new IllegalArgumentException("an itinerary needs at least one segment");
        }
        List<Layover> layovers = new ArrayList<>();
        for (int i = 1; i < segments.size(); i++) {
            Flight inbound = segments.get(i - 1);
            Flight outbound = segments.get(i);
            layovers.add(new Layover(
                    inbound.destination(),
                    Duration.between(inbound.arrival(), outbound.departure()),
                    !rules.isDomesticConnection(inbound, outbound)));
        }
        Flight first = segments.get(0);
        Flight last = segments.get(segments.size() - 1);
        BigDecimal price = segments.stream().map(Flight::price).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Itinerary(
                List.copyOf(segments),
                List.copyOf(layovers),
                Duration.between(first.departure(), last.arrival()),
                price);
    }

    public int stops() {
        return segments.size() - 1;
    }

    /** Stable identifier built from flight numbers, e.g. {@code SP101-SP205}. */
    public String id() {
        return String.join("-", segments.stream().map(Flight::flightNumber).toList());
    }
}
