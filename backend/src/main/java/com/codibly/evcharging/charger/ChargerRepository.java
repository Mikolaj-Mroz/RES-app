package com.codibly.evcharging.charger;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChargerRepository extends JpaRepository<ChargerEntity, UUID> {

    List<ChargerEntity> findAllByOrderByCodeAsc();
}
