package com.skypath.api;

import com.skypath.domain.FlightNetwork;
import com.skypath.search.Itinerary;
import com.skypath.search.ItinerarySearchService;
import java.util.Comparator;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class FlightSearchController {

    private final ItinerarySearchService searchService;
    private final FlightNetwork network;

    public FlightSearchController(ItinerarySearchService searchService, FlightNetwork network) {
        this.searchService = searchService;
        this.network = network;
    }

    /** Lists known airports so the UI can offer autocomplete and validate codes client-side. */
    @GetMapping("/airports")
    public List<AirportDto> airports() {
        return network.airports().stream()
                .sorted(Comparator.comparing(a -> a.code()))
                .map(AirportDto::from)
                .toList();
    }

    /**
     * Searches itineraries. Parameters are taken as raw strings so that every validation problem is
     * reported together in our own error format instead of Spring's default conversion error.
     */
    @GetMapping("/search")
    public SearchResponse search(
            @RequestParam(required = false) String origin,
            @RequestParam(required = false) String destination,
            @RequestParam(required = false) String date) {
        SearchRequest request = SearchRequest.parse(origin, destination, date);
        List<Itinerary> results = searchService.search(request.origin(), request.destination(), request.date());
        return new SearchResponse(
                AirportDto.from(network.airport(request.origin()).orElseThrow()),
                AirportDto.from(network.airport(request.destination()).orElseThrow()),
                request.date(),
                results.size(),
                results.stream().map(SearchResponse.ItineraryDto::from).toList());
    }
}
