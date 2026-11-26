package com.codibly.evcharging.energy;

import java.time.Instant;
import java.util.List;

public record ForecastSnapshot(
        List<GenerationInterval> intervals,
        Instant fetchedAt,
        boolean staleData
) {
}
