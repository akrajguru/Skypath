package com.skypath.search;

import com.skypath.domain.Airport;
import com.skypath.domain.Flight;
import com.skypath.domain.FlightNetwork;
import org.springframework.cache.annotation.Cacheable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds every valid itinerary of up to {@link ConnectionRules#maxSegments()} flights between two
 * airports for a given departure date.
 *
 * <h2>Algorithm</h2>
 * A depth-limited depth-first search over flights (not airports): the state is "the flight I just
 * landed on". Starting from every flight that leaves the origin on the requested local date, we
 * expand only to flights that leave the arrival airport inside the legal layover window. Because
 * the network keeps each airport's departures sorted by instant, that window is a binary search
 * plus a scan of only the candidate flights, so the work is proportional to the number of
 * <em>legal</em> connections rather than to the size of the whole schedule.
 *
 * <p>Pruning rules:
 * <ul>
 *   <li>never revisit an airport within one itinerary (A→B→A→C is never useful to a traveller and
 *       also guarantees termination);</li>
 *   <li>stop expanding once the destination is reached — passing through it would be a loop;</li>
 *   <li>stop at the segment limit.</li>
 * </ul>
 *
 * <p>Results are sorted by total travel time, then price, then fewer stops, then departure time,
 * so the order is fully deterministic.
 */
public class ItinerarySearchService {

    static final Comparator<Itinerary> RESULT_ORDER = Comparator
            .comparing(Itinerary::totalDuration)
            .thenComparing(Itinerary::totalPrice)
            .thenComparingInt(Itinerary::stops)
            .thenComparing(it -> it.segments().get(0).departure().toInstant())
            .thenComparing(Itinerary::id);

    private final FlightNetwork network;
    private final ConnectionRules rules;

    public ItinerarySearchService(FlightNetwork network, ConnectionRules rules) {
        this.network = network;
        this.rules = rules;
    }
    @Cacheable("searches")
    public List<Itinerary> search(String originCode, String destinationCode, LocalDate date) {
        Airport origin = requireAirport(originCode, "origin");
        Airport destination = requireAirport(destinationCode, "destination");
        if (origin.equals(destination)) {
            throw new SearchException(SearchException.Reason.SAME_ORIGIN_AND_DESTINATION, "destination",
                    "Origin and destination must be different airports");
        }
        boolean domesticOnly = origin.sameCountryAs(destination);
        List<Itinerary> results = new ArrayList<>();
        Deque<Flight> path = new ArrayDeque<>();
        Set<String> visited = new HashSet<>();
        visited.add(origin.code());

        for (Flight first : network.departuresOn(origin.code(), date)) {
                extend(first, destination, path, visited, results, domesticOnly);
        }

        results.sort(RESULT_ORDER);
        return results;
    }

    private void extend(Flight flight, Airport destination, Deque<Flight> path, Set<String> visited, List<Itinerary> results, boolean domesticOnly) {
        String arrivalCode = flight.destination().code();
        if (domesticOnly && !flight.destination().sameCountryAs(destination)) {
            return; // a domestic trip never routes through another country
        }
        if (!visited.add(arrivalCode)) {
            return; // would revisit an airport
        }
        path.addLast(flight);
        try {
            if (arrivalCode.equals(destination.code())) {
                results.add(Itinerary.of(List.copyOf(path), rules));
                return;
            }
            if (path.size() >= rules.maxSegments()) {
                return;
            }
            Instant earliest = flight.arrival().toInstant().plus(rules.shortestPossibleLayover());
            Instant latest = flight.arrival().toInstant().plus(rules.maxLayover());
            for (Flight next : network.departuresBetween(arrivalCode, earliest, latest)) {
                // The window above used the smaller minimum; apply the exact domestic/international rule here.
                if (rules.canConnect(flight, next)) {
                    extend(next, destination, path, visited, results, domesticOnly);
                }
            }
        } finally {
            path.removeLast();
            visited.remove(arrivalCode);
        }
    }

    private Airport requireAirport(String code, String field) {
        return network.airport(code).orElseThrow(() -> new SearchException(
                SearchException.Reason.UNKNOWN_AIRPORT, field, "Unknown airport code '" + code + "'"));
    }
}
