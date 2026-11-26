package com.codibly.evcharging.energy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CarbonIntensityClientTest {

    @Test
    void shouldParseTimestampsWithoutSecondsDeduplicateAndSortChronologically() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.carbonintensity.org.uk");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CarbonIntensityClient client = new CarbonIntensityClient(builder.build());

        String body = """
                {
                  "data": [
                    {
                      "from": "2026-11-26T08:00Z",
                      "to": "2026-11-26T08:30Z",
                      "generationmix": [
                        {"fuel": "biomass", "perc": 5.0},
                        {"fuel": "nuclear", "perc": 10.0},
                        {"fuel": "hydro", "perc": 3.0},
                        {"fuel": "wind", "perc": 30.0},
                        {"fuel": "solar", "perc": 2.0},
                        {"fuel": "gas", "perc": 50.0}
                      ]
                    },
                    {
                      "from": "2026-11-26T07:30Z",
                      "to": "2026-11-26T08:00Z",
                      "generationmix": [
                        {"fuel": "biomass", "perc": 4.0},
                        {"fuel": "nuclear", "perc": 11.0},
                        {"fuel": "hydro", "perc": 2.0},
                        {"fuel": "wind", "perc": 20.0},
                        {"fuel": "solar", "perc": 1.0},
                        {"fuel": "gas", "perc": 62.0}
                      ]
                    },
                    {
                      "from": "2026-11-26T07:30Z",
                      "to": "2026-11-26T08:00Z",
                      "generationmix": [
                        {"fuel": "gas", "perc": 99.0}
                      ]
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://api.carbonintensity.org.uk/generation/2026-11-25T00:00Z/2026-11-29T00:00Z"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        List<GenerationInterval> intervals = client.fetchGenerationIntervals(
                LocalDate.of(2026, 11, 25),
                LocalDate.of(2026, 11, 29)
        );

        server.verify();
        assertThat(intervals).hasSize(2);
        assertThat(intervals.get(0).from()).isEqualTo(Instant.parse("2026-11-26T07:30:00Z"));
        assertThat(intervals.get(0).to()).isEqualTo(Instant.parse("2026-11-26T08:00:00Z"));
        assertThat(intervals.get(0).cleanEnergyPercentage()).isCloseTo(38.0, within(0.001));
        assertThat(intervals.get(0).fuelPercentages().get("coal")).isEqualTo(0.0);
        assertThat(intervals.get(1).from()).isEqualTo(Instant.parse("2026-11-26T08:00:00Z"));
        assertThat(intervals.get(1).cleanEnergyPercentage()).isCloseTo(50.0, within(0.001));
    }
}
