package com.codibly.evcharging.reservation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record CreateReservationRequest(
        @NotNull UUID chargerId,
        @NotNull Instant startTime,
        @Min(1) @Max(6) int durationHours
) {
}
