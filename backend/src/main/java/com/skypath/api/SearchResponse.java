package com.skypath.api;

import com.skypath.domain.Flight;
import com.skypath.search.Itinerary;
import com.skypath.search.Layover;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Wire format of a search. Times are ISO-8601 with the airport's UTC offset
 * (e.g. {@code 2024-03-15T08:30:00-04:00}) so clients can show local time and still do correct
 * arithmetic; durations are whole minutes to keep clients free of duration parsing.
 */
public record SearchResponse(
        AirportDto origin,
        AirportDto destination,
        LocalDate date,
        int count,
        List<ItineraryDto> itineraries) {

    public record ItineraryDto(
            String id,
            int stops,
            List<SegmentDto> segments,
            List<LayoverDto> layovers,
            long totalDurationMinutes,
            BigDecimal totalPrice) {

        static ItineraryDto from(Itinerary it) {
            return new ItineraryDto(
                    it.id(),
                    it.stops(),
                    it.segments().stream().map(SegmentDto::from).toList(),
                    it.layovers().stream().map(LayoverDto::from).toList(),
                    it.totalDuration().toMinutes(),
                    it.totalPrice());
        }
    }

    public record SegmentDto(
            String flightNumber,
            String airline,
            String aircraft,
            AirportDto origin,
            AirportDto destination,
            OffsetDateTime departureTime,
            OffsetDateTime arrivalTime,
            long durationMinutes,
            BigDecimal price) {

        static SegmentDto from(Flight f) {
            return new SegmentDto(
                    f.flightNumber(),
                    f.airline(),
                    f.aircraft(),
                    AirportDto.from(f.origin()),
                    AirportDto.from(f.destination()),
                    f.departure().toOffsetDateTime(),
                    f.arrival().toOffsetDateTime(),
                    f.duration().toMinutes(),
                    f.price());
        }
    }

    public record LayoverDto(AirportDto airport, long durationMinutes, boolean international) {

        static LayoverDto from(Layover l) {
            return new LayoverDto(AirportDto.from(l.airport()), l.duration().toMinutes(), l.international());
        }
    }
}
