package com.codibly.evcharging.energy;

import com.codibly.evcharging.energy.dto.EnergyMixResponse;
import com.codibly.evcharging.energy.dto.OptimalWindowResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Validated
public class EnergyController {

    private final EnergyAnalyticsService energyAnalyticsService;

    public EnergyController(EnergyAnalyticsService energyAnalyticsService) {
        this.energyAnalyticsService = energyAnalyticsService;
    }

    @GetMapping("/energy-mix")
    public EnergyMixResponse getEnergyMix(
            @RequestParam(name = "timezone", defaultValue = "UTC") String timezone) {
        return energyAnalyticsService.getEnergyMix(timezone);
    }

    @GetMapping("/optimal-window")
    public OptimalWindowResponse findOptimalWindow(
            @RequestParam(name = "durationHours") @Min(1) @Max(6) int durationHours,
            @RequestParam(name = "chargerId", required = false) UUID chargerId) {
        return energyAnalyticsService.findOptimalWindow(durationHours, chargerId);
    }
}
