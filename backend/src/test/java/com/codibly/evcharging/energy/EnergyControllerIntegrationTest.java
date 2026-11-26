package com.codibly.evcharging.energy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codibly.evcharging.TestcontainersConfiguration;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EnergyControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CarbonIntensityClient carbonIntensityClient;

    @BeforeEach
    void stubForecast() {
        Instant base = Instant.now().truncatedTo(ChronoUnit.HOURS).minus(Duration.ofHours(24));
        List<GenerationInterval> slots = new ArrayList<>();
        for (int i = 0; i < 160; i++) {
            Instant from = base.plus(Duration.ofMinutes(30L * i));
            double wind = (i >= 54 && i < 60) ? 85.0 : 40.0;
            Map<String, Double> fuels = new LinkedHashMap<>();
            fuels.put("biomass", 5.0);
            fuels.put("nuclear", 10.0);
            fuels.put("hydro", 2.0);
            fuels.put("wind", wind);
            fuels.put("solar", 3.0);
            fuels.put("gas", 100.0 - (20.0 + wind));
            fuels.put("imports", 0.0);
            fuels.put("coal", 0.0);
            fuels.put("other", 0.0);
            slots.add(new GenerationInterval(from, from.plus(Duration.ofMinutes(30)), fuels, 20.0 + wind));
        }
        given(carbonIntensityClient.fetchGenerationIntervals(any(), any())).willReturn(slots);
    }

    @Test
    void shouldReturnThreeDayEnergyMixForRequestedTimezone() throws Exception {
        mockMvc.perform(get("/api/energy-mix").param("timezone", "Europe/Warsaw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("Europe/Warsaw"))
                .andExpect(jsonPath("$.staleData").value(false))
                .andExpect(jsonPath("$.days.length()").value(3))
                .andExpect(jsonPath("$.forecastSeries").isArray());
    }

    @Test
    void shouldRejectInvalidTimezoneWith400() throws Exception {
        mockMvc.perform(get("/api/energy-mix").param("timezone", "Invalid/Zone"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TIMEZONE"));
    }

    @Test
    void shouldReturnOptimalWindowAndValidateDurationRange() throws Exception {
        mockMvc.perform(get("/api/optimal-window").param("durationHours", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durationHours").value(3))
                .andExpect(jsonPath("$.startTime").isNotEmpty())
                .andExpect(jsonPath("$.endTime").isNotEmpty())
                .andExpect(jsonPath("$.cleanEnergyPercentage").isNumber());

        mockMvc.perform(get("/api/optimal-window").param("durationHours", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/optimal-window").param("durationHours", "7"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
