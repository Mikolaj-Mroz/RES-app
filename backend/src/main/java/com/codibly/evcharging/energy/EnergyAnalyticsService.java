package com.codibly.evcharging.energy;

import com.codibly.evcharging.charger.ChargerRepository;
import com.codibly.evcharging.energy.dto.DayEnergyMix;
import com.codibly.evcharging.energy.dto.EnergyMixResponse;
import com.codibly.evcharging.energy.dto.ForecastPoint;
import com.codibly.evcharging.energy.dto.OptimalWindowResponse;
import com.codibly.evcharging.exception.BadRequestException;
import com.codibly.evcharging.exception.ConflictException;
import com.codibly.evcharging.exception.ResourceNotFoundException;
import com.codibly.evcharging.exception.ServiceUnavailableException;
import com.codibly.evcharging.reservation.ReservationEntity;
import com.codibly.evcharging.reservation.ReservationRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class EnergyAnalyticsService {

    private static final long HALF_HOUR_SECONDS = 1800L;
    private static final int DAYS_IN_SUMMARY = 3;
    private static final double TIE_EPSILON = 1e-9;

    private final ForecastCacheService forecastCacheService;
    private final ChargerRepository chargerRepository;
    private final ReservationRepository reservationRepository;
    private final Clock clock;

    @Autowired
    public EnergyAnalyticsService(
            ForecastCacheService forecastCacheService,
            ChargerRepository chargerRepository,
            ReservationRepository reservationRepository,
            Clock clock) {
        this.forecastCacheService = forecastCacheService;
        this.chargerRepository = chargerRepository;
        this.reservationRepository = reservationRepository;
        this.clock = clock;
    }

    EnergyAnalyticsService(ForecastCacheService forecastCacheService, Clock clock) {
        this(forecastCacheService, null, null, clock);
    }

    public EnergyMixResponse getEnergyMix(String timezoneParam) {
        ZoneId zoneId = resolveZoneId(timezoneParam);
        ForecastSnapshot snapshot = forecastCacheService.getForecast();
        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, zoneId);

        List<DayEnergyMix> rawDays = new ArrayList<>(DAYS_IN_SUMMARY);
        int cleanestIndex = -1;
        double bestCleanAvg = Double.NEGATIVE_INFINITY;

        for (int offset = 0; offset < DAYS_IN_SUMMARY; offset++) {
            LocalDate date = today.plusDays(offset);
            Instant dayStart = date.atStartOfDay(zoneId).toInstant();
            Instant dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant();
            int expectedIntervals = (int) (Duration.between(dayStart, dayEnd).toMinutes() / 30);

            List<GenerationInterval> daySlots = snapshot.intervals().stream()
                    .filter(slot -> !slot.from().isBefore(dayStart) && slot.from().isBefore(dayEnd))
                    .toList();

            DayEnergyMix dayMix = summarizeDay(date, daySlots, expectedIntervals);
            rawDays.add(dayMix);

            if (dayMix.intervalCount() > 0 && dayMix.cleanEnergyPercentage() > bestCleanAvg + TIE_EPSILON) {
                bestCleanAvg = dayMix.cleanEnergyPercentage();
                cleanestIndex = offset;
            }
        }

        List<DayEnergyMix> days = new ArrayList<>(DAYS_IN_SUMMARY);
        for (int i = 0; i < rawDays.size(); i++) {
            DayEnergyMix day = rawDays.get(i);
            days.add(new DayEnergyMix(
                    day.date(),
                    day.intervalCount(),
                    day.expectedIntervals(),
                    day.partial(),
                    i == cleanestIndex,
                    day.cleanEnergyPercentage(),
                    day.fuelShares()
            ));
        }

        Instant seriesStart = floorToHalfHour(now);
        Instant seriesEnd = seriesStart.plus(Duration.ofHours(48));
        List<ForecastPoint> forecastSeries = snapshot.intervals().stream()
                .filter(slot -> !slot.from().isBefore(seriesStart) && !slot.to().isAfter(seriesEnd))
                .map(slot -> new ForecastPoint(slot.from(), slot.to(), round2(slot.cleanEnergyPercentage())))
                .toList();

        return new EnergyMixResponse(
                zoneId.getId(),
                snapshot.fetchedAt(),
                snapshot.staleData(),
                List.copyOf(days),
                forecastSeries
        );
    }

    public OptimalWindowResponse findOptimalWindow(int durationHours) {
        return findOptimalWindow(durationHours, null);
    }

    public OptimalWindowResponse findOptimalWindow(int durationHours, UUID chargerId) {
        if (durationHours < 1 || durationHours > 6) {
            throw new BadRequestException(
                    "INVALID_DURATION",
                    "Charging duration must be between 1 and 6 full hours."
            );
        }

        Instant now = clock.instant();
        Instant nextSlotStart = ceilToStrictFutureHalfHour(now);
        Instant horizonEnd = nextSlotStart.plus(Duration.ofHours(48));

        List<ReservationEntity> activeBookings = List.of();
        if (chargerId != null) {
            if (chargerRepository == null || reservationRepository == null || !chargerRepository.existsById(chargerId)) {
                throw new ResourceNotFoundException("CHARGER_NOT_FOUND", "Charger not found.");
            }
            activeBookings = reservationRepository.findActiveForChargerOverlappingRange(
                    chargerId, nextSlotStart, horizonEnd);
        }

        ForecastSnapshot snapshot = forecastCacheService.getForecast();
        List<GenerationInterval> candidates = snapshot.intervals().stream()
                .filter(slot -> Duration.between(slot.from(), slot.to()).toMinutes() == 30)
                .filter(slot -> slot.from().isAfter(now) && !slot.to().isAfter(horizonEnd))
                .toList();

        int requiredSlots = durationHours * 2;
        if (candidates.size() < requiredSlots) {
            throw new ServiceUnavailableException(
                    "INSUFFICIENT_FORECAST_DATA",
                    "Insufficient contiguous forecast data for a " + durationHours + "-hour charging window."
            );
        }

        boolean sawContiguousWindow = false;
        boolean found = false;
        Instant bestStart = null;
        Instant bestEnd = null;
        double bestAvg = Double.NEGATIVE_INFINITY;

        for (int i = 0; i <= candidates.size() - requiredSlots; i++) {
            if (!isContiguous(candidates, i, requiredSlots)) {
                continue;
            }
            sawContiguousWindow = true;
            Instant windowStart = candidates.get(i).from();
            Instant windowEnd = candidates.get(i + requiredSlots - 1).to();
            if (!activeBookings.isEmpty() && overlapsAny(activeBookings, windowStart, windowEnd)) {
                continue;
            }

            double sum = 0.0;
            for (int j = 0; j < requiredSlots; j++) {
                sum += candidates.get(i + j).cleanEnergyPercentage();
            }
            double avg = sum / requiredSlots;
            if (!found || avg > bestAvg + TIE_EPSILON) {
                found = true;
                bestAvg = avg;
                bestStart = windowStart;
                bestEnd = windowEnd;
            }
        }

        if (!found) {
            if (chargerId != null && sawContiguousWindow) {
                throw new ConflictException(
                        "NO_AVAILABLE_OPTIMAL_WINDOW",
                        "No free contiguous charging window is available for this charger in the next 48 hours."
                );
            }
            throw new ServiceUnavailableException(
                    "INSUFFICIENT_FORECAST_DATA",
                    "Insufficient contiguous forecast data for a " + durationHours + "-hour charging window."
            );
        }

        return new OptimalWindowResponse(
                bestStart,
                bestEnd,
                durationHours,
                round2(bestAvg),
                snapshot.staleData()
        );
    }

    private boolean overlapsAny(List<ReservationEntity> bookings, Instant windowStart, Instant windowEnd) {
        for (ReservationEntity booking : bookings) {
            if (booking.getStartTime().isBefore(windowEnd) && booking.getEndTime().isAfter(windowStart)) {
                return true;
            }
        }
        return false;
    }

    private DayEnergyMix summarizeDay(
            LocalDate date,
            List<GenerationInterval> daySlots,
            int expectedIntervals) {
        int count = daySlots.size();
        Set<String> allFuelKeys = new LinkedHashSet<>(GenerationInterval.CANONICAL_FUELS);
        for (GenerationInterval slot : daySlots) {
            allFuelKeys.addAll(slot.fuelPercentages().keySet());
        }

        Map<String, Double> fuelShares = new LinkedHashMap<>();
        if (count == 0) {
            for (String fuel : allFuelKeys) {
                fuelShares.put(fuel, 0.0);
            }
            return new DayEnergyMix(date, 0, expectedIntervals, true, false, 0.0, fuelShares);
        }

        for (String fuel : allFuelKeys) {
            double total = 0.0;
            for (GenerationInterval slot : daySlots) {
                total += slot.fuelPercentages().getOrDefault(fuel, 0.0);
            }
            fuelShares.put(fuel, round2(total / count));
        }

        double cleanTotal = daySlots.stream()
                .mapToDouble(GenerationInterval::cleanEnergyPercentage)
                .sum();

        return new DayEnergyMix(
                date,
                count,
                expectedIntervals,
                count < expectedIntervals,
                false,
                round2(cleanTotal / count),
                fuelShares
        );
    }

    private boolean isContiguous(List<GenerationInterval> slots, int startIndex, int count) {
        for (int offset = 0; offset < count - 1; offset++) {
            Instant currentEnd = slots.get(startIndex + offset).to();
            Instant nextStart = slots.get(startIndex + offset + 1).from();
            if (!currentEnd.equals(nextStart)) {
                return false;
            }
        }
        return true;
    }

    private ZoneId resolveZoneId(String timezoneParam) {
        if (timezoneParam == null || timezoneParam.isBlank()) {
            return ZoneOffset.UTC;
        }
        try {
            return ZoneId.of(timezoneParam.trim());
        } catch (DateTimeException ex) {
            throw new BadRequestException("INVALID_TIMEZONE", "Invalid IANA timezone: " + timezoneParam);
        }
    }

    private Instant floorToHalfHour(Instant instant) {
        long flooredSlot = Math.floorDiv(instant.getEpochSecond(), HALF_HOUR_SECONDS) * HALF_HOUR_SECONDS;
        return Instant.ofEpochSecond(flooredSlot);
    }

    private Instant ceilToStrictFutureHalfHour(Instant instant) {
        long nextSlot = (Math.floorDiv(instant.getEpochSecond(), HALF_HOUR_SECONDS) + 1) * HALF_HOUR_SECONDS;
        return Instant.ofEpochSecond(nextSlot);
    }

    private double round2(double value) {
        return BigDecimal.valueOf(value)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
