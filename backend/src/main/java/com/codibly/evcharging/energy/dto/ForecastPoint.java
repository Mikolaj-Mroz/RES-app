package com.codibly.evcharging.energy.dto;

import java.time.Instant;

public record ForecastPoint(
        Instant from,
        Instant to,
        double cleanEnergyPercentage
) {
}
