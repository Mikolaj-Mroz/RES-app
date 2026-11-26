package com.codibly.evcharging.reservation.dto;

import com.codibly.evcharging.charger.ChargerEntity;
import com.codibly.evcharging.reservation.ReservationEntity;
import com.codibly.evcharging.reservation.ReservationStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        UUID chargerId,
        String chargerCode,
        String chargerName,
        String chargerLocation,
        int chargerPowerKw,
        String chargerConnectorType,
        Instant startTime,
        Instant endTime,
        int durationHours,
        ReservationStatus status,
        @JsonProperty("isMine") boolean isMine,
        Instant createdAt,
        Instant cancelledAt
) {

    public static ReservationResponse from(ReservationEntity entity, boolean isMine) {
        ChargerEntity charger = entity.getCharger();
        return new ReservationResponse(
                entity.getId(),
                charger.getId(),
                charger.getCode(),
                charger.getName(),
                charger.getLocation(),
                charger.getPowerKw(),
                charger.getConnectorType(),
                entity.getStartTime(),
                entity.getEndTime(),
                entity.getDurationHours(),
                entity.getStatus(),
                isMine,
                entity.getCreatedAt(),
                entity.getCancelledAt()
        );
    }
}
