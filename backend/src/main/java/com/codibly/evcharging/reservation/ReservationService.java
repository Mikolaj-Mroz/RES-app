package com.codibly.evcharging.reservation;

import com.codibly.evcharging.charger.ChargerEntity;
import com.codibly.evcharging.charger.ChargerRepository;
import com.codibly.evcharging.exception.BadRequestException;
import com.codibly.evcharging.exception.ConflictException;
import com.codibly.evcharging.exception.ForbiddenOperationException;
import com.codibly.evcharging.exception.ResourceNotFoundException;
import com.codibly.evcharging.reservation.dto.CreateReservationRequest;
import com.codibly.evcharging.reservation.dto.ReservationResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

    private static final long SLOT_STEP_SECONDS = 1800L;
    private static final long MAX_RANGE_DAYS = 31L;

    private final ReservationRepository evBookingRepo;
    private final ChargerRepository evChargerRepo;
    private final Clock utcClock;

    public ReservationService(
            ReservationRepository evBookingRepo,
            ChargerRepository evChargerRepo,
            Clock utcClock) {
        this.evBookingRepo = evBookingRepo;
        this.evChargerRepo = evChargerRepo;
        this.utcClock = utcClock;
    }

    @Transactional
    public ReservationResponse createReservation(CreateReservationRequest payload, UUID browserSessionUuid) {
        requireSession(browserSessionUuid);
        int hours = payload.durationHours();
        if (hours < 1 || hours > 6) {
            throw new BadRequestException("INVALID_DURATION", "Charging duration must be 1 to 6 full hours.");
        }
        Instant slotStart = payload.startTime();
        verifyHalfHourBoundary(slotStart);
        Instant now = ensureFutureChargingStart(slotStart);

        ChargerEntity charger = evChargerRepo.findById(payload.chargerId())
                .orElseThrow(() -> new ResourceNotFoundException("CHARGER_NOT_FOUND", "Charger not found."));
        Instant slotEnd = slotStart.plus(Duration.ofHours(hours));
        if (evBookingRepo.existsActiveOverlap(charger.getId(), slotStart, slotEnd)) {
            throw new ConflictException(
                    "RESERVATION_CONFLICT",
                    "Selected time slot overlaps an existing active booking on this charger.");
        }
        ReservationEntity saved = evBookingRepo.saveAndFlush(new ReservationEntity(
                UUID.randomUUID(), charger, browserSessionUuid, slotStart, slotEnd, hours, now));
        return ReservationResponse.from(saved, true);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> listCalendarReservations(
            Instant windowStart,
            Instant windowEnd,
            UUID browserSessionUuid) {
        if (windowStart == null || windowEnd == null || !windowEnd.isAfter(windowStart)
                || Duration.between(windowStart, windowEnd).toDays() > MAX_RANGE_DAYS) {
            throw new BadRequestException("INVALID_TIME_RANGE", "Provide a valid time range up to 31 days.");
        }
        return evBookingRepo.findActiveOverlappingRange(windowStart, windowEnd).stream()
                .map(row -> ReservationResponse.from(
                        row, browserSessionUuid != null && browserSessionUuid.equals(row.getClientId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> listMyReservations(UUID browserSessionUuid, boolean includeCancelled) {
        requireSession(browserSessionUuid);
        List<ReservationEntity> rows = includeCancelled
                ? evBookingRepo.findAllByClientIdOrderByStartTimeDesc(browserSessionUuid)
                : evBookingRepo.findAllByClientIdAndStatusOrderByStartTimeDesc(
                        browserSessionUuid, ReservationStatus.ACTIVE);
        return rows.stream().map(row -> ReservationResponse.from(row, true)).toList();
    }

    @Transactional
    public ReservationResponse cancelReservation(UUID bookingUuid, UUID browserSessionUuid) {
        requireSession(browserSessionUuid);
        ReservationEntity target = evBookingRepo.findByIdWithCharger(bookingUuid)
                .orElseThrow(() -> new ResourceNotFoundException("RESERVATION_NOT_FOUND", "Reservation not found."));
        if (!browserSessionUuid.equals(target.getClientId())) {
            throw new ForbiddenOperationException(
                    "FORBIDDEN_RESERVATION_ACTION",
                    "You can only cancel your own reservations.");
        }
        if (target.getStatus() == ReservationStatus.CANCELLED) {
            throw new ConflictException("ALREADY_CANCELLED", "Reservation is already cancelled.");
        }
        target.cancel(utcClock.instant());
        return ReservationResponse.from(evBookingRepo.saveAndFlush(target), true);
    }

    private void requireSession(UUID browserSessionUuid) {
        if (browserSessionUuid == null) {
            throw new BadRequestException("MISSING_CLIENT_ID", "Header X-Client-Id is required.");
        }
    }

    private void verifyHalfHourBoundary(Instant slotStart) {
        if (slotStart.getNano() != 0 || Math.floorMod(slotStart.getEpochSecond(), SLOT_STEP_SECONDS) != 0) {
            throw new BadRequestException(
                    "INVALID_START_SLOT",
                    "Reservation start time must align to :00 or :30 half-hour boundaries.");
        }
    }

    private Instant ensureFutureChargingStart(Instant slotStart) {
        Instant now = utcClock.instant();
        if (!slotStart.isAfter(now)) {
            throw new BadRequestException("START_TIME_IN_PAST", "Reservation cannot start in the past.");
        }
        return now;
    }
}
