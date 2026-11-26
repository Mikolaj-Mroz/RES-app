package com.codibly.evcharging.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codibly.evcharging.TestcontainersConfiguration;
import com.codibly.evcharging.charger.ChargerEntity;
import com.codibly.evcharging.charger.ChargerRepository;
import java.sql.SQLException;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ReservationSlotAndOverlapTest {

    private static final UUID BAY_ONE = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID BAY_TWO = UUID.fromString("11111111-1111-4111-8111-111111111102");
    private static final UUID SESSION_A = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");

    @Autowired private MockMvc mvc;
    @Autowired private ReservationRepository bookingRepo;
    @Autowired private ChargerRepository chargerRepo;

    private Instant tomorrowNoon;

    @BeforeEach
    void resetBookings() {
        bookingRepo.deleteAll();
        tomorrowNoon = Instant.now().truncatedTo(ChronoUnit.DAYS).plus(Duration.ofDays(1)).plus(Duration.ofHours(12));
    }

    @Test
    void shouldBookHalfHourSlotAndValidateInputsAndRejectOverlaps() throws Exception {
        Instant halfPast = tomorrowNoon.plus(Duration.ofMinutes(30));
        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_A.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody(BAY_ONE, halfPast, 3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.endTime").value(halfPast.plus(Duration.ofHours(3)).toString()))
                .andExpect(jsonPath("$.isMine").value(true))
                .andExpect(jsonPath("$.clientId").doesNotExist());

        // Same-charger overlap -> 409; touching boundary & second charger -> 201
        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_A.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody(BAY_ONE, tomorrowNoon.plus(Duration.ofHours(2)), 2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RESERVATION_CONFLICT"));
        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_A.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody(BAY_TWO, halfPast, 3)))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_A.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody(BAY_ONE, halfPast.plus(Duration.ofHours(3)), 2)))
                .andExpect(status().isCreated());

        // Validation guards: past, :15 slot, duration 0/7, missing/bad header, unknown charger
        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_A.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody(BAY_ONE, tomorrowNoon.minus(Duration.ofDays(2)), 1)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("START_TIME_IN_PAST"));
        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_A.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody(BAY_ONE, tomorrowNoon.plus(Duration.ofMinutes(15)), 1)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_START_SLOT"));
        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_A.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(jsonBody(BAY_ONE, tomorrowNoon, 0)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody(BAY_ONE, tomorrowNoon, 1)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MISSING_CLIENT_ID"));
        mvc.perform(post("/api/reservations").header("X-Client-Id", "bad-uuid")
                        .contentType(MediaType.APPLICATION_JSON).content(jsonBody(BAY_ONE, tomorrowNoon, 1)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_CLIENT_ID"));
        mvc.perform(post("/api/reservations").header("X-Client-Id", SESSION_A.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(jsonBody(UUID.randomUUID(), tomorrowNoon, 1)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CHARGER_NOT_FOUND"));
    }

    @Test
    void shouldEnforcePostgresGistExclusionConstraintAtDatabaseLevel() {
        ChargerEntity bayOne = chargerRepo.findById(BAY_ONE).orElseThrow();
        Instant slotStart = tomorrowNoon.plus(Duration.ofHours(6));
        bookingRepo.saveAndFlush(new ReservationEntity(
                UUID.randomUUID(), bayOne, SESSION_A, slotStart, slotStart.plus(Duration.ofHours(2)), 2, Instant.now()));

        ReservationEntity overlapping = new ReservationEntity(
                UUID.randomUUID(), bayOne, SESSION_A,
                slotStart.plus(Duration.ofHours(1)), slotStart.plus(Duration.ofHours(3)), 2, Instant.now());

        assertThatThrownBy(() -> bookingRepo.saveAndFlush(overlapping))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> {
                    Throwable cause = ex.getCause();
                    while (cause != null && !(cause instanceof SQLException)) {
                        cause = cause.getCause();
                    }
                    assertThat(cause).isInstanceOf(SQLException.class);
                    assertThat(((SQLException) cause).getSQLState()).isEqualTo("23P01");
                });
    }

    private String jsonBody(UUID chargerId, Instant start, int hours) {
        return """
                {"chargerId":"%s","startTime":"%s","durationHours":%d}
                """.formatted(chargerId, start, hours);
    }
}
