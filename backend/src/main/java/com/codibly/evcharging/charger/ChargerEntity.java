package com.codibly.evcharging.charger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "chargers")
public class ChargerEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 200)
    private String location;

    @Column(name = "power_kw", nullable = false)
    private int powerKw;

    @Column(name = "connector_type", nullable = false, length = 32)
    private String connectorType;

    protected ChargerEntity() {
    }

    public ChargerEntity(
            UUID id,
            String code,
            String name,
            String location,
            int powerKw,
            String connectorType) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.location = location;
        this.powerKw = powerKw;
        this.connectorType = connectorType;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getLocation() {
        return location;
    }

    public int getPowerKw() {
        return powerKw;
    }

    public String getConnectorType() {
        return connectorType;
    }
}
