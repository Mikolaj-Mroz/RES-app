package com.codibly.evcharging.charger;

import java.util.UUID;

public record ChargerResponse(
        UUID id,
        String code,
        String name,
        String location,
        int powerKw,
        String connectorType
) {

    public static ChargerResponse from(ChargerEntity entity) {
        return new ChargerResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getLocation(),
                entity.getPowerKw(),
                entity.getConnectorType()
        );
    }
}
