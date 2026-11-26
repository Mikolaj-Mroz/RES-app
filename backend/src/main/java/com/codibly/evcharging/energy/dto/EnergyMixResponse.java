package com.codibly.evcharging.energy.dto;

import java.time.Instant;
import java.util.List;

public record EnergyMixResponse(
        String timezone,
        Instant fetchedAt,
        boolean staleData,
        List<DayEnergyMix> days,
        List<ForecastPoint> forecastSeries
) {
}
