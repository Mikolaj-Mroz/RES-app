package com.codibly.evcharging.energy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.codibly.evcharging.charger.ChargerEntity;
import com.codibly.evcharging.charger.ChargerRepository;
import com.codibly.evcharging.energy.dto.EnergyMixResponse;
import com.codibly.evcharging.energy.dto.OptimalWindowResponse;
import com.codibly.evcharging.exception.BadRequestException;
import com.codibly.evcharging.exception.ServiceUnavailableException;
import com.codibly.evcharging.reservation.ReservationEntity;
import com.codibly.evcharging.reservation.ReservationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EnergyAnalyticsServiceTest {

    @Test
    void shouldGroupThreeDaysInUserTimezoneHandlePartialDayAndExcludePriorBoundarySlot() {
        ForecastCacheService cacheService = mock(ForecastCacheService.class);
        Instant now = Instant.parse("2026-11-26T10:15:00Z");
        EnergyAnalyticsService service = new EnergyAnalyticsService(cacheService, Clock.fixed(now, ZoneOffset.UTC));

        // Prior UTC slot 2026-11-25T22:30Z -> 23:00Z (which is 23:30-00:00 in Europe/Warsaw on Nov 25)
        // Must NOT be included in Nov 26 Warsaw mix.
        List<GenerationInterval> slots = new ArrayList<>();
        slots.add(slot("2026-11-25T22:30:00Z", 99.0));
        // 2026-11-25T23:00Z..23:30Z is 2026-11-26T00:00..00:30 in Europe/Warsaw (Day 1)
        slots.addAll(contiguousSlots(Instant.parse("2026-11-25T23:00:00Z"), 48, 40.0));
        // Day 2 in Europe/Warsaw: cleanest day (70%)
        slots.addAll(contiguousSlots(Instant.parse("2026-11-26T23:00:00Z"), 48, 70.0));
        // Day 3 in Europe/Warsaw: partial forecast with only 20 slots (50%)
        slots.addAll(contiguousSlots(Instant.parse("2026-11-27T23:00:00Z"), 20, 50.0));

        when(cacheService.getForecast()).thenReturn(new ForecastSnapshot(slots, now, false));

        EnergyMixResponse response = service.getEnergyMix("Europe/Warsaw");

        assertThat(response.timezone()).isEqualTo("Europe/Warsaw");
        assertThat(response.days()).hasSize(3);

        assertThat(response.days().get(0).date()).isEqualTo(LocalDate.of(2026, 11, 26));
        assertThat(response.days().get(0).intervalCount()).isEqualTo(48);
        assertThat(response.days().get(0).partial()).isFalse();
        assertThat(response.days().get(0).cleanestDay()).isFalse();
        assertThat(response.days().get(0).cleanEnergyPercentage()).isEqualTo(40.0);

        assertThat(response.days().get(1).date()).isEqualTo(LocalDate.of(2026, 11, 27));
        assertThat(response.days().get(1).intervalCount()).isEqualTo(48);
        assertThat(response.days().get(1).cleanestDay()).isTrue();
        assertThat(response.days().get(1).cleanEnergyPercentage()).isEqualTo(70.0);

        assertThat(response.days().get(2).date()).isEqualTo(LocalDate.of(2026, 11, 28));
        assertThat(response.days().get(2).intervalCount()).isEqualTo(20);
        assertThat(response.days().get(2).expectedIntervals()).isEqualTo(48);
        assertThat(response.days().get(2).partial()).isTrue();
        assertThat(response.days().get(2).cleanEnergyPercentage()).isEqualTo(50.0);
    }

    @Test
    void shouldRejectInvalidTimezone() {
        ForecastCacheService cacheService = mock(ForecastCacheService.class);
        EnergyAnalyticsService service = new EnergyAnalyticsService(
                cacheService,
                Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC)
        );

        assertThatThrownBy(() -> service.getEnergyMix("Mars/Olympus"))
                .isInstanceOf(BadRequestException.class)
                .extracting("code")
                .isEqualTo("INVALID_TIMEZONE");
    }

    @Test
    void shouldFindCleanestContiguousWindowAcrossMidnightAndSkipGapsAndBreakTiesEarliest() {
        ForecastCacheService cacheService = mock(ForecastCacheService.class);
        Instant now = Instant.parse("2026-11-26T10:15:00Z");
        EnergyAnalyticsService service = new EnergyAnalyticsService(cacheService, Clock.fixed(now, ZoneOffset.UTC));

        List<GenerationInterval> slots = new ArrayList<>();
        // Current in-progress slot (10:00 -> 10:30) has 100%, must NOT be selected
        slots.add(slot("2026-11-26T10:00:00Z", 100.0));
        // Future baseline slots up to 22:30
        slots.addAll(contiguousSlots(Instant.parse("2026-11-26T10:30:00Z"), 24, 30.0));
        // Earliest 2h tie window across midnight: 23:00Z..01:00Z (4 slots at 80%)
        slots.addAll(contiguousSlots(Instant.parse("2026-11-26T23:00:00Z"), 4, 80.0));
        // Gap at 01:00-01:30Z breaks high-value slots around 01:30Z
        slots.add(slot("2026-11-27T01:30:00Z", 95.0));
        slots.add(slot("2026-11-27T02:00:00Z", 95.0));
        // Missing 02:30-03:00Z slot -> cannot form a 2h (4-slot) window!
        slots.add(slot("2026-11-27T03:00:00Z", 95.0));
        slots.add(slot("2026-11-27T03:30:00Z", 95.0));
        // Later equal 80% 2h window at 06:00-08:00Z (must lose tie to 23:00-01:00Z)
        slots.addAll(contiguousSlots(Instant.parse("2026-11-27T06:00:00Z"), 4, 80.0));

        when(cacheService.getForecast()).thenReturn(new ForecastSnapshot(slots, now, false));

        OptimalWindowResponse optimal = service.findOptimalWindow(2);

        assertThat(optimal.startTime()).isEqualTo(Instant.parse("2026-11-26T23:00:00Z"));
        assertThat(optimal.endTime()).isEqualTo(Instant.parse("2026-11-27T01:00:00Z"));
        assertThat(optimal.durationHours()).isEqualTo(2);
        assertThat(optimal.cleanEnergyPercentage()).isEqualTo(80.0);
    }

    @Test
    void shouldFailWhenGapsPreventAnyContiguousWindow() {
        ForecastCacheService cacheService = mock(ForecastCacheService.class);
        Instant now = Instant.parse("2026-11-26T10:00:00Z");
        EnergyAnalyticsService service = new EnergyAnalyticsService(cacheService, Clock.fixed(now, ZoneOffset.UTC));

        // 3 future slots, but with a gap in the middle -> cannot form a 1h (2-slot) window? Wait: first two are disconnected from third:
        List<GenerationInterval> slots = List.of(
                slot("2026-11-26T10:30:00Z", 60.0),
                slot("2026-11-26T11:30:00Z", 70.0),
                slot("2026-11-26T12:30:00Z", 80.0)
        );
        when(cacheService.getForecast()).thenReturn(new ForecastSnapshot(slots, now, false));

        assertThatThrownBy(() -> service.findOptimalWindow(1))
                .isInstanceOf(ServiceUnavailableException.class)
                .extracting("code")
                .isEqualTo("INSUFFICIENT_FORECAST_DATA");
    }

    @Test
    void shouldSkipBookedSlotsWhenChargerIdIsProvided() {
        ForecastCacheService cacheService = mock(ForecastCacheService.class);
        ChargerRepository chargerRepo = mock(ChargerRepository.class);
        ReservationRepository reservationRepo = mock(ReservationRepository.class);
        Instant now = Instant.parse("2026-11-26T10:00:00Z");
        UUID chargerId = UUID.fromString("11111111-1111-4111-8111-111111111101");

        EnergyAnalyticsService service = new EnergyAnalyticsService(
                cacheService, chargerRepo, reservationRepo, Clock.fixed(now, ZoneOffset.UTC));

        List<GenerationInterval> slots = new ArrayList<>();
        // Best window 11:00-13:00 (90%) -> will be blocked by an active booking
        slots.addAll(contiguousSlots(Instant.parse("2026-11-26T11:00:00Z"), 4, 90.0));
        // Second-best window 13:00-15:00 (75%) -> free!
        slots.addAll(contiguousSlots(Instant.parse("2026-11-26T13:00:00Z"), 4, 75.0));

        ChargerEntity charger = new ChargerEntity(chargerId, "CHG-01", "Bay #1", "London", 150, "CCS2");
        ReservationEntity existing = new ReservationEntity(
                UUID.randomUUID(), charger, UUID.randomUUID(),
                Instant.parse("2026-11-26T11:00:00Z"), Instant.parse("2026-11-26T13:00:00Z"), 2, now);

        when(cacheService.getForecast()).thenReturn(new ForecastSnapshot(slots, now, false));
        when(chargerRepo.existsById(chargerId)).thenReturn(true);
        when(reservationRepo.findActiveForChargerOverlappingRange(eq(chargerId), any(), any()))
                .thenReturn(List.of(existing));

        OptimalWindowResponse optimal = service.findOptimalWindow(2, chargerId);

        assertThat(optimal.startTime()).isEqualTo(Instant.parse("2026-11-26T13:00:00Z"));
        assertThat(optimal.endTime()).isEqualTo(Instant.parse("2026-11-26T15:00:00Z"));
        assertThat(optimal.cleanEnergyPercentage()).isEqualTo(75.0);
    }

    private List<GenerationInterval> contiguousSlots(Instant start, int count, double cleanPct) {
        List<GenerationInterval> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Instant from = start.plus(Duration.ofMinutes(30L * i));
            list.add(slot(from, cleanPct));
        }
        return list;
    }

    private GenerationInterval slot(String fromIso, double cleanPct) {
        return slot(Instant.parse(fromIso), cleanPct);
    }

    private GenerationInterval slot(Instant from, double cleanPct) {
        Map<String, Double> fuels = new LinkedHashMap<>();
        fuels.put("biomass", 0.0);
        fuels.put("nuclear", 0.0);
        fuels.put("hydro", 0.0);
        fuels.put("wind", cleanPct);
        fuels.put("solar", 0.0);
        fuels.put("gas", Math.max(0.0, 100.0 - cleanPct));
        fuels.put("imports", 0.0);
        fuels.put("coal", 0.0);
        fuels.put("other", 0.0);
        return new GenerationInterval(from, from.plus(Duration.ofMinutes(30)), fuels, cleanPct);
    }
}
