package com.codibly.evcharging.energy;

import com.codibly.evcharging.exception.ServiceUnavailableException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ForecastCacheService {

    private static final Logger log = LoggerFactory.getLogger(ForecastCacheService.class);

    private final CarbonIntensityClient client;
    private final Clock clock;
    private final Cache<String, CachedForecast> cache;
    private final AtomicReference<CachedForecast> lastKnownGood = new AtomicReference<>();

    public ForecastCacheService(
            CarbonIntensityClient client,
            Clock clock,
            @Value("${app.cache.forecast-ttl-minutes:15}") long ttlMinutes) {
        this.client = client;
        this.clock = clock;
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(ttlMinutes))
                .ticker(() -> TimeUnit.MILLISECONDS.toNanos(clock.millis()))
                .maximumSize(8)
                .build();
    }

    public ForecastSnapshot getForecast() {
        LocalDate todayUtc = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        String cacheKey = "forecast:" + todayUtc;

        CachedForecast cached = cache.getIfPresent(cacheKey);
        if (cached != null) {
            return new ForecastSnapshot(cached.intervals(), cached.fetchedAt(), false);
        }

        try {
            List<GenerationInterval> intervals = client.fetchGenerationIntervals(
                    todayUtc.minusDays(1),
                    todayUtc.plusDays(3)
            );
            CachedForecast fresh = new CachedForecast(intervals, clock.instant());
            cache.put(cacheKey, fresh);
            lastKnownGood.set(fresh);
            return new ForecastSnapshot(fresh.intervals(), fresh.fetchedAt(), false);
        } catch (Exception ex) {
            CachedForecast backup = lastKnownGood.get();
            if (backup != null) {
                log.warn("Failed to refresh UK Carbon Intensity forecast; serving stale snapshot from {}",
                        backup.fetchedAt(), ex);
                return new ForecastSnapshot(backup.intervals(), backup.fetchedAt(), true);
            }
            throw new ServiceUnavailableException(
                    "UPSTREAM_UNAVAILABLE",
                    "UK Carbon Intensity API is currently unavailable."
            );
        }
    }

    private record CachedForecast(List<GenerationInterval> intervals, Instant fetchedAt) {
    }
}
