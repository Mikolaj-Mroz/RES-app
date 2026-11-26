package com.codibly.evcharging.energy;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record GenerationInterval(
        Instant from,
        Instant to,
        Map<String, Double> fuelPercentages,
        double cleanEnergyPercentage
) {

    public static final Set<String> CLEAN_FUELS = Set.of(
            "biomass", "nuclear", "hydro", "wind", "solar"
    );

    public static final List<String> CANONICAL_FUELS = List.of(
            "biomass", "nuclear", "hydro", "wind", "solar",
            "gas", "imports", "coal", "other"
    );

    public GenerationInterval {
        fuelPercentages = Collections.unmodifiableMap(new LinkedHashMap<>(fuelPercentages));
    }
}
