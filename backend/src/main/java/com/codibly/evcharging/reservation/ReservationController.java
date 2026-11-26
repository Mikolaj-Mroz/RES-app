package com.codibly.evcharging.reservation;

import com.codibly.evcharging.reservation.dto.CreateReservationRequest;
import com.codibly.evcharging.reservation.dto.ReservationResponse;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService evBookingService;

    public ReservationController(ReservationService evBookingService) {
        this.evBookingService = evBookingService;
    }

    @GetMapping
    public List<ReservationResponse> listCalendar(
            @RequestParam Instant from,
            @RequestParam Instant to,
            @RequestHeader(name = "X-Client-Id", required = false) UUID clientId) {
        return evBookingService.listCalendarReservations(from, to, clientId);
    }

    @GetMapping("/mine")
    public List<ReservationResponse> listMine(
            @RequestHeader("X-Client-Id") UUID clientId,
            @RequestParam(name = "includeCancelled", defaultValue = "false") boolean includeCancelled) {
        return evBookingService.listMyReservations(clientId, includeCancelled);
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> create(
            @RequestHeader("X-Client-Id") UUID clientId,
            @Valid @RequestBody CreateReservationRequest payload) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(evBookingService.createReservation(payload, clientId));
    }

    @DeleteMapping("/{id}")
    public ReservationResponse cancel(
            @PathVariable UUID id,
            @RequestHeader("X-Client-Id") UUID clientId) {
        return evBookingService.cancelReservation(id, clientId);
    }
}
