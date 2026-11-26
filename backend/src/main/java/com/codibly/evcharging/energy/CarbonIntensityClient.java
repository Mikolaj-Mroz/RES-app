package com.codibly.evcharging.energy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class CarbonIntensityClient {

    private final RestClient carbonApiRestClient;

    public CarbonIntensityClient(RestClient carbonApiRestClient) {
        this.carbonApiRestClient = carbonApiRestClient;
    }

    public List<GenerationInterval> fetchGenerationIntervals(LocalDate fromUtcDate, LocalDate toUtcDate) {
        String fromParam = fromUtcDate + "T00:00Z";
        String toParam = toUtcDate + "T00:00Z";

        UkGenerationResponse response = carbonApiRestClient.get()
                .uri("/generation/{from}/{to}", fromParam, toParam)
                .retrieve()
                .body(UkGenerationResponse.class);

        if (response == null || response.data() == null || response.data().isEmpty()) {
            throw new RestClientException("Empty response from UK Carbon Intensity API");
        }

        Map<Instant, GenerationInterval> deduplicated = new LinkedHashMap<>();
        for (UkGenerationSlot slot : response.data()) {
            if (slot == null || slot.from() == null || slot.to() == null || slot.generationmix() == null) {
                continue;
            }
            Instant from = OffsetDateTime.parse(slot.from()).toInstant();
            Instant to = OffsetDateTime.parse(slot.to()).toInstant();

            Map<String, Double> fuels = new LinkedHashMap<>();
            for (String canonical : GenerationInterval.CANONICAL_FUELS) {
                fuels.put(canonical, 0.0);
            }
            double cleanSum = 0.0;
            for (UkFuelMix mix : slot.generationmix()) {
                if (mix == null || mix.fuel() == null) {
                    continue;
                }
                String key = mix.fuel().toLowerCase(Locale.ROOT).trim();
                fuels.put(key, mix.perc());
                if (GenerationInterval.CLEAN_FUELS.contains(key)) {
                    cleanSum += mix.perc();
                }
            }

            deduplicated.putIfAbsent(from, new GenerationInterval(from, to, fuels, cleanSum));
        }

        if (deduplicated.isEmpty()) {
            throw new RestClientException("No valid generation slots returned by UK Carbon Intensity API");
        }

        return deduplicated.values().stream()
                .sorted(Comparator.comparing(GenerationInterval::from))
                .toList();
    }

    private record UkGenerationResponse(List<UkGenerationSlot> data) {
    }

    private record UkGenerationSlot(String from, String to, List<UkFuelMix> generationmix) {
    }

    private record UkFuelMix(String fuel, double perc) {
    }
}
