package com.skypath.search;

import com.skypath.domain.Flight;
import java.time.Duration;
import java.util.Objects;

/**
 * The business rules that decide whether two flights can be chained into one itinerary.
 *
 * <ul>
 *   <li>The outbound flight must leave from the same airport the inbound flight landed at
 *       (no JFK→LGA transfers).</li>
 *   <li>The layover — measured between real instants, so time zones are irrelevant — must be at
 *       least the minimum connection time and at most {@code maxLayover}.</li>
 *   <li>The minimum is the domestic one only if the inbound and outbound flights are both inside
 *       the same country; any border crossing on either side of the connection makes it
 *       international.</li>
 * </ul>
 */
public record ConnectionRules(
        Duration minDomesticLayover,
        Duration minInternationalLayover,
        Duration maxLayover,
        int maxSegments) {

    public static final ConnectionRules DEFAULT =
            new ConnectionRules(Duration.ofMinutes(45), Duration.ofMinutes(90), Duration.ofHours(6), 3);

    public ConnectionRules {
        Objects.requireNonNull(minDomesticLayover);
        Objects.requireNonNull(minInternationalLayover);
        Objects.requireNonNull(maxLayover);
        if (minDomesticLayover.isNegative() || minInternationalLayover.isNegative()) {
            throw new IllegalArgumentException("minimum layovers must not be negative");
        }
        if (maxLayover.compareTo(minDomesticLayover) < 0 || maxLayover.compareTo(minInternationalLayover) < 0) {
            throw new IllegalArgumentException("maximum layover must be at least the minimum layover");
        }
        if (maxSegments < 1) {
            throw new IllegalArgumentException("maxSegments must be at least 1");
        }
    }

    /** The smaller of the two minimums: no connection can ever be shorter than this. */
    public Duration shortestPossibleLayover() {
        return minDomesticLayover.compareTo(minInternationalLayover) <= 0 ? minDomesticLayover : minInternationalLayover;
    }

    /** Domestic = inbound origin, connection airport and outbound destination share one country. */
    public boolean isDomesticConnection(Flight inbound, Flight outbound) {
        return inbound.origin().sameCountryAs(inbound.destination())
                && outbound.origin().sameCountryAs(outbound.destination())
                && inbound.destination().sameCountryAs(outbound.origin());
    }

    public Duration minimumLayover(Flight inbound, Flight outbound) {
        return isDomesticConnection(inbound, outbound) ? minDomesticLayover : minInternationalLayover;
    }

    public boolean canConnect(Flight inbound, Flight outbound) {
        //redundant check, keeping it for function re-usability
        if (!inbound.destination().code().equals(outbound.origin().code())) {
            return false;
        }
        Duration layover = Duration.between(inbound.arrival(), outbound.departure());
        return layover.compareTo(minimumLayover(inbound, outbound)) >= 0 && layover.compareTo(maxLayover) <= 0;
    }
}
