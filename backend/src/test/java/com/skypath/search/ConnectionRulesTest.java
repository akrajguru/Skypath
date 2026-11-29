package com.skypath.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConnectionRulesTest {

    private final ConnectionRules rules = ConnectionRules.DEFAULT;

    @ParameterizedTest(name = "domestic layover of {0} -> valid={1}")
    @CsvSource({"10:44, false", "10:45, true", "16:00, true", "16:01, false"})
    void domesticLayoverBoundaries(String departure, boolean valid) {
        // Lands ORD 10:00 local; next flight leaves ORD at the given local time.
        TestNetwork n = new TestNetwork()
                .flight("A", "JFK", "ORD", "2024-03-15T08:30", "2024-03-15T10:00", 100)
                .flight("B", "ORD", "LAX", "2024-03-15T" + departure, "2024-03-15T23:00", 100);
        assertThat(rules.canConnect(n.get("A"), n.get("B"))).isEqualTo(valid);
    }

    @ParameterizedTest(name = "international layover of {0} -> valid={1}")
    @CsvSource({"11:29, false", "11:30, true", "16:00, true", "16:01, false"})
    void internationalLayoverBoundaries(String departure, boolean valid) {
        // JFK -> LHR -> CDG: same connection airport but the onward flight crosses a border.
        TestNetwork n = new TestNetwork()
                .flight("A", "JFK", "LHR", "2024-03-14T22:00", "2024-03-15T10:00", 500)
                .flight("B", "LHR", "CDG", "2024-03-15T" + departure, "2024-03-15T19:00", 100);
        assertThat(rules.isDomesticConnection(n.get("A"), n.get("B"))).isFalse();
        assertThat(rules.canConnect(n.get("A"), n.get("B"))).isEqualTo(valid);
    }

    @Test
    void connectionIsInternationalIfTheInboundFlightCrossedABorder() {
        // LHR -> JFK -> LAX: the JFK connection is between a US arrival and a US departure, but the
        // passenger arrived internationally (immigration, customs), so the 90-minute rule applies.
        TestNetwork n = new TestNetwork()
                .flight("A", "LHR", "JFK", "2024-03-15T09:00", "2024-03-15T12:00", 500)
                .flight("B", "JFK", "LAX", "2024-03-15T13:00", "2024-03-15T16:30", 100);
        assertThat(rules.isDomesticConnection(n.get("A"), n.get("B"))).isFalse();
        assertThat(rules.canConnect(n.get("A"), n.get("B"))).isFalse();
    }

    @Test
    void layoverIsMeasuredInRealTimeAcrossTimeZones() {
        // Arrive ORD 10:00 CDT (15:00Z). Depart ... "11:00" in the dataset is ORD-local, so 60 min.
        TestNetwork n = new TestNetwork()
                .flight("A", "JFK", "ORD", "2024-03-15T09:00", "2024-03-15T10:00", 100)
                .flight("B", "ORD", "DEN", "2024-03-15T11:00", "2024-03-15T12:30", 100);
        assertThat(rules.canConnect(n.get("A"), n.get("B"))).isTrue();
    }

    @Test
    void cannotChangeAirportsDuringALayover() {
        TestNetwork n = new TestNetwork()
                .flight("A", "LAX", "JFK", "2024-03-15T06:00", "2024-03-15T14:30", 100)
                .flight("B", "LGA", "ORD", "2024-03-15T17:00", "2024-03-15T18:30", 100);
        assertThat(rules.canConnect(n.get("A"), n.get("B"))).isFalse();
    }

    @Test
    void rejectsInconsistentConfiguration() {
        assertThatThrownBy(() -> new ConnectionRules(Duration.ofHours(1), Duration.ofHours(2), Duration.ofMinutes(30), 3))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConnectionRules(Duration.ofMinutes(45), Duration.ofMinutes(90), Duration.ofHours(6), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
