package com.skypath.domain;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;

/**
 * A single scheduled flight. Departure and arrival are stored as {@link ZonedDateTime}s in the
 * origin/destination airport's own zone: this keeps the local time the traveller sees while making
 * comparisons ({@code toInstant()}) and durations time-zone correct.
 */
public record Flight(
        String flightNumber,
        String airline,
        Airport origin,
        Airport destination,
        ZonedDateTime departure,
        ZonedDateTime arrival,
        BigDecimal price,
        String aircraft) {

    public Duration duration() {
        return Duration.between(departure, arrival);
    }

    /** The calendar date of departure as seen at the origin airport. */
    public LocalDate localDepartureDate() {
        return departure.toLocalDate();
    }
}
