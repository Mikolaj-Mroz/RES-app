package com.codibly.evcharging.energy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.codibly.evcharging.exception.ServiceUnavailableException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

class ForecastCacheServiceTest {

    @Test
    void shouldServeCachedFreshDataAndFallbackToStaleOnUpstreamError() {
        CarbonIntensityClient client = mock(CarbonIntensityClient.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-11-26T10:00:00Z"));
        ForecastCacheService service = new ForecastCacheService(client, clock, 15);

        List<GenerationInterval> sample = List.of(
                new GenerationInterval(
                        Instant.parse("2026-11-26T10:00:00Z"),
                        Instant.parse("2026-11-26T10:30:00Z"),
                        Map.of("wind", 45.0),
                        45.0
                )
        );
        when(client.fetchGenerationIntervals(any(), any())).thenReturn(sample);

        ForecastSnapshot first = service.getForecast();
        assertThat(first.staleData()).isFalse();
        assertThat(first.intervals()).hasSize(1);

        clock.advance(Duration.ofMinutes(10));
        ForecastSnapshot second = service.getForecast();
        assertThat(second.staleData()).isFalse();
        verify(client, times(1)).fetchGenerationIntervals(any(), any());

        clock.advance(Duration.ofMinutes(6));
        when(client.fetchGenerationIntervals(any(), any()))
                .thenThrow(new RestClientException("Upstream timeout"));

        ForecastSnapshot stale = service.getForecast();
        assertThat(stale.staleData()).isTrue();
        assertThat(stale.intervals()).hasSize(1);
        assertThat(stale.fetchedAt()).isEqualTo(Instant.parse("2026-11-26T10:00:00Z"));
        verify(client, times(2)).fetchGenerationIntervals(any(), any());
    }

    @Test
    void shouldThrowServiceUnavailableWhenColdCacheUpstreamFails() {
        CarbonIntensityClient client = mock(CarbonIntensityClient.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-11-26T10:00:00Z"));
        ForecastCacheService service = new ForecastCacheService(client, clock, 15);

        when(client.fetchGenerationIntervals(any(), any()))
                .thenThrow(new RestClientException("Connection refused"));

        assertThatThrownBy(service::getForecast)
                .isInstanceOf(ServiceUnavailableException.class)
                .extracting("code")
                .isEqualTo("UPSTREAM_UNAVAILABLE");
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant initial) {
            this.instant = initial;
        }

        void advance(Duration duration) {
            this.instant = this.instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
