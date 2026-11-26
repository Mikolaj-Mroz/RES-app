package com.codibly.evcharging.energy.dto;

import java.time.Instant;

public record OptimalWindowResponse(
        Instant startTime,
        Instant endTime,
        int durationHours,
        double cleanEnergyPercentage,
        boolean staleData
) {
}
