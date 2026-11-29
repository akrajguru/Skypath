package com.skypath.api;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** Full-stack tests against the real dataset (loaded from ../flights.json as configured by default). */
@SpringBootTest
@AutoConfigureMockMvc
class FlightSearchControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void searchReturnsItinerariesWithLocalTimesAndOffsets() throws Exception {
        mvc.perform(get("/api/search").param("origin", "jfk").param("destination", "LAX").param("date", "2024-03-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origin.code", is("JFK")))
                .andExpect(jsonPath("$.count", greaterThan(0)))
                .andExpect(jsonPath("$.itineraries[0].stops", is(0)))
                .andExpect(jsonPath("$.itineraries[0].segments[0].departureTime").value(org.hamcrest.Matchers.endsWith("-04:00")))
                .andExpect(jsonPath("$.itineraries[*].totalDurationMinutes", everyItem(greaterThan(0))));
    }

    @Test
    void sydToLaxDurationIsPositiveAcrossTheDateLine() throws Exception {
        mvc.perform(get("/api/search").param("origin", "SYD").param("destination", "LAX").param("date", "2024-03-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itineraries[*].totalDurationMinutes", everyItem(greaterThan(0))));
    }

    @Test
    void unknownAirportIsA400WithFieldPointer() throws Exception {
        mvc.perform(get("/api/search").param("origin", "XXX").param("destination", "LAX").param("date", "2024-03-15"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("UNKNOWN_AIRPORT")))
                .andExpect(jsonPath("$.fieldErrors[0].field", is("origin")));
    }

    @Test
    void sameOriginAndDestinationIsA400() throws Exception {
        mvc.perform(get("/api/search").param("origin", "JFK").param("destination", "JFK").param("date", "2024-03-15"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("SAME_ORIGIN_AND_DESTINATION")));
    }

    @Test
    void reportsAllMalformedParametersAtOnce() throws Exception {
        mvc.perform(get("/api/search").param("origin", "J1").param("date", "15/03/2024"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_ERROR")))
                .andExpect(jsonPath("$.fieldErrors", hasSize(3)));
    }

    @Test
    void dateWithoutFlightsIsAnEmptySuccess() throws Exception {
        mvc.perform(get("/api/search").param("origin", "JFK").param("destination", "LAX").param("date", "2030-01-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count", is(0)))
                .andExpect(jsonPath("$.itineraries", hasSize(0)));
    }

    @Test
    void listsAirports() throws Exception {
        mvc.perform(get("/api/airports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(25)))
                .andExpect(jsonPath("$[0].code", is("AMS")));
    }

    @Test
    void healthEndpointIsUp() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
