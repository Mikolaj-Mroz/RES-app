package com.codibly.evcharging.reservation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codibly.evcharging.TestcontainersConfiguration;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ReservationSessionAndCancelTest {

    private static final UUID BAY_ONE = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID BAY_TWO = UUID.fromString("11111111-1111-4111-8111-111111111102");
    private static final UUID SESSION_A = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
    private static final UUID SESSION_B = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");

    @Autowired private MockMvc mvc;
    @Autowired private ReservationRepository bookingRepo;
    @Autowired private ObjectMapper json;

    private Instant dayAfterNoon;

    @BeforeEach
    void clearBookings() {
        bookingRepo.deleteAll();
        dayAfterNoon = Instant.now().truncatedTo(ChronoUnit.DAYS).plus(Duration.ofDays(2)).plus(Duration.ofHours(10));
    }

    @Test
    void shouldMaskCalendarOwnershipEnforceCancelPermissionsAndAllowRebooking() throws Exception {
        String createdJson = mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_A.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(BAY_ONE, dayAfterNoon, 2)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String bookingAId = json.readTree(createdJson).get("id").asText();

        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_B.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(BAY_TWO, dayAfterNoon, 2)))
                .andExpect(status().isCreated());

        // Calendar shows both: only SESSION_A is marked isMine=true, clientId never serialized
        mvc.perform(get("/api/reservations")
                        .header("X-Client-Id", SESSION_A.toString())
                        .param("from", dayAfterNoon.minus(Duration.ofHours(2)).toString())
                        .param("to", dayAfterNoon.plus(Duration.ofHours(6)).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].isMine").value(true))
                .andExpect(jsonPath("$[1].isMine").value(false))
                .andExpect(jsonPath("$[0].clientId").doesNotExist())
                .andExpect(jsonPath("$[1].clientId").doesNotExist());

        // Non-owner cancel -> 403; owner cancel -> 200 CANCELLED; second cancel -> 409
        mvc.perform(delete("/api/reservations/{id}", bookingAId).header("X-Client-Id", SESSION_B.toString()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN_RESERVATION_ACTION"));
        mvc.perform(delete("/api/reservations/{id}", bookingAId).header("X-Client-Id", SESSION_A.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty());
        mvc.perform(delete("/api/reservations/{id}", bookingAId).header("X-Client-Id", SESSION_A.toString()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_CANCELLED"));

        // /mine filters active vs includeCancelled=true
        mvc.perform(get("/api/reservations/mine").header("X-Client-Id", SESSION_A.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/reservations/mine").header("X-Client-Id", SESSION_A.toString())
                        .param("includeCancelled", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("CANCELLED"));

        // Freed slot can immediately be re-booked by SESSION_B
        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_B.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(BAY_ONE, dayAfterNoon, 2)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.isMine").value(true));
    }

    private String bookingBody(UUID chargerId, Instant start, int hours) {
        return """
                {"chargerId":"%s","startTime":"%s","durationHours":%d}
                """.formatted(chargerId, start, hours);
    }
}
