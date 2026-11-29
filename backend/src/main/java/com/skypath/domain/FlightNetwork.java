package com.skypath.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.time.LocalDate;

/**
 * Immutable, read-optimised view of the dataset.
 *
 * <p>Flights are grouped by origin airport and sorted by departure instant. That lets the search
 * find "all flights leaving X between t1 and t2" with a binary search plus a short scan instead
 * of a full pass over every flight, which is what keeps the connection search cheap.
 */
public final class FlightNetwork {

    private static final Comparator<Flight> BY_DEPARTURE =
            Comparator.comparing((Flight f) -> f.departure().toInstant())
                    .thenComparing(Flight::flightNumber);

    private final Map<String, Airport> airportsByCode;
    private final Map<String, List<Flight>> departuresByAirport;
    private final int flightCount;

    public FlightNetwork(Collection<Airport> airports, Collection<Flight> flights) {
        Map<String, Airport> airportMap = new HashMap<>();
        airports.forEach(a -> airportMap.put(a.code(), a));
        this.airportsByCode = Map.copyOf(airportMap);

        Map<String, List<Flight>> grouped = new HashMap<>();
        for (Flight flight : flights) {
            grouped.computeIfAbsent(flight.origin().code(), k -> new ArrayList<>()).add(flight);
        }
        Map<String, List<Flight>> sorted = new HashMap<>();
        grouped.forEach((code, list) -> sorted.put(code, list.stream().sorted(BY_DEPARTURE).toList()));
        this.departuresByAirport = Map.copyOf(sorted);
        this.flightCount = flights.size();
    }

    public Optional<Airport> airport(String code) {
        return Optional.ofNullable(airportsByCode.get(code));
    }

    public Collection<Airport> airports() {
        return airportsByCode.values();
    }

    public int flightCount() {
        return flightCount;
    }

    /** All flights leaving {@code airportCode}, ordered by departure instant. */
    public List<Flight> departuresFrom(String airportCode) {
        return departuresByAirport.getOrDefault(airportCode, List.of());
    }

    /** Flights leaving {@code airportCode} on the given local calendar date, ordered by departure. */
    public List<Flight> departuresOn(String airportCode, LocalDate date) {
        List<Flight> departures = departuresFrom(airportCode);
        int start = firstDepartingOnOrAfter(departures, date);
        int end = start;
        while (end < departures.size() && departures.get(end).localDepartureDate().equals(date)) {
            end++;
        }
        return departures.subList(start, end);
    }

    /** Lower-bound binary search: index of the first flight whose local departure date is not before {@code date}. */
    private static int firstDepartingOnOrAfter(List<Flight> departures, LocalDate date) {
        int lo = 0;
        int hi = departures.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (departures.get(mid).localDepartureDate().isBefore(date)) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /**
     * Flights leaving {@code airportCode} whose departure instant lies in {@code [from, to]}
     * (both inclusive).
     */
    public List<Flight> departuresBetween(String airportCode, Instant from, Instant to) {
        List<Flight> departures = departuresFrom(airportCode);
        int start = firstDepartingAtOrAfter(departures, from);
        int end = start;
        while (end < departures.size() && !departures.get(end).departure().toInstant().isAfter(to)) {
            end++;
        }
        return departures.subList(start, end);
    }
    /*

    Binary Search for optimized search of first flight object of departure at/after start Instant
     */

    private static int firstDepartingAtOrAfter(List<Flight> departures, Instant instant) {
        int lo = 0;
        int hi = departures.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (departures.get(mid).departure().toInstant().isBefore(instant)) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }
}
