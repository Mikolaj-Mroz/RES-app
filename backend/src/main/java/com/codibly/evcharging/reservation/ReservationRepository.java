package com.codibly.evcharging.reservation;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<ReservationEntity, UUID> {

    @Query("""
            SELECT COUNT(r) > 0
            FROM ReservationEntity r
            WHERE r.charger.id = :chargerId
              AND r.status = com.codibly.evcharging.reservation.ReservationStatus.ACTIVE
              AND r.startTime < :endTime
              AND r.endTime > :startTime
            """)
    boolean existsActiveOverlap(
            @Param("chargerId") UUID chargerId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime);

    @Query("""
            SELECT r
            FROM ReservationEntity r
            JOIN FETCH r.charger c
            WHERE r.status = com.codibly.evcharging.reservation.ReservationStatus.ACTIVE
              AND r.startTime < :to
              AND r.endTime > :from
            ORDER BY c.code ASC, r.startTime ASC
            """)
    List<ReservationEntity> findActiveOverlappingRange(
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Query("""
            SELECT r
            FROM ReservationEntity r
            JOIN FETCH r.charger
            WHERE r.clientId = :clientId
            ORDER BY r.startTime DESC
            """)
    List<ReservationEntity> findAllByClientIdOrderByStartTimeDesc(@Param("clientId") UUID clientId);

    @Query("""
            SELECT r
            FROM ReservationEntity r
            JOIN FETCH r.charger
            WHERE r.clientId = :clientId
              AND r.status = :status
            ORDER BY r.startTime DESC
            """)
    List<ReservationEntity> findAllByClientIdAndStatusOrderByStartTimeDesc(
            @Param("clientId") UUID clientId,
            @Param("status") ReservationStatus status);

    @Query("""
            SELECT r
            FROM ReservationEntity r
            WHERE r.charger.id = :chargerId
              AND r.status = com.codibly.evcharging.reservation.ReservationStatus.ACTIVE
              AND r.startTime < :to
              AND r.endTime > :from
            """)
    List<ReservationEntity> findActiveForChargerOverlappingRange(
            @Param("chargerId") UUID chargerId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Query("""
            SELECT r
            FROM ReservationEntity r
            JOIN FETCH r.charger
            WHERE r.id = :id
            """)
    Optional<ReservationEntity> findByIdWithCharger(@Param("id") UUID id);
}
