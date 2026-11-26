package com.codibly.evcharging.energy.dto;

import java.time.LocalDate;
import java.util.Map;

public record DayEnergyMix(
        LocalDate date,
        int intervalCount,
        int expectedIntervals,
        boolean partial,
        boolean cleanestDay,
        double cleanEnergyPercentage,
        Map<String, Double> fuelShares
) {
}
