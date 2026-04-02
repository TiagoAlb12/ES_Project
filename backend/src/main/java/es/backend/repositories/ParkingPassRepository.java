package es.backend.repositories;

import es.backend.entity.ParkingPass;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ParkingPassRepository extends JpaRepository<ParkingPass, Long> {
    
    List<ParkingPass> findByZoneId(Long zoneId);
    
    List<ParkingPass> findByIssuedById(Long userId);
    
    List<ParkingPass> findByIsPermanent(Boolean isPermanent);
    List<ParkingPass> findByIssuedByIdAndIsPermanent(Long userId, Boolean isPermanent);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.zone.id = :zoneId AND p.isPermanent = true")
    List<ParkingPass> findPermanentReservationsByZoneId(@Param("zoneId") Long zoneId);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.space.id = :spaceId AND p.reservationDate = :date AND p.isPermanent = false")
    List<ParkingPass> findBySpaceIdAndReservationDate(@Param("spaceId") Long spaceId, @Param("date") LocalDate date);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.space.id = :spaceId " +
           "AND p.reservationDate BETWEEN :startDate AND :endDate " +
           "AND p.isPermanent = false")
    List<ParkingPass> findBySpaceIdAndReservationDateBetween(
            @Param("spaceId") Long spaceId, 
            @Param("startDate") LocalDate startDate, 
            @Param("endDate") LocalDate endDate);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.space.id = :spaceId " +
           "AND p.reservationDate >= :date " +
           "AND p.isPermanent = false")
    List<ParkingPass> findBySpaceIdAndReservationDateGreaterThanEqual(
            @Param("spaceId") Long spaceId, 
            @Param("date") LocalDate date);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.space.id = :spaceId AND p.isPermanent = true")
    List<ParkingPass> findBySpaceIdAndIsPermanent(@Param("spaceId") Long spaceId, @Param("isPermanent") boolean isPermanent);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.space.id = :spaceId")
    List<ParkingPass> findBySpaceId(@Param("spaceId") Long spaceId);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.space.id = :spaceId " +
           "AND p.validFrom <= :currentTime " +
           "AND p.validUntil >= :currentTime " +
           "AND p.isPermanent = false")
    List<ParkingPass> findActiveReservationsForSpaceAtTime(
            @Param("spaceId") Long spaceId, 
            @Param("currentTime") LocalDateTime currentTime);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.reservationDate = :date AND p.isPermanent = false")
    List<ParkingPass> findByReservationDate(@Param("date") LocalDate date);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.zone.id = :zoneId AND p.reservationDate = :date AND p.isPermanent = false")
    List<ParkingPass> findByZoneIdAndReservationDate(@Param("zoneId") Long zoneId, @Param("date") LocalDate date);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.zone.id = :zoneId AND p.space.id = :spaceId AND p.reservationDate = :date AND p.isPermanent = false")
    List<ParkingPass> findByZoneIdAndSpaceIdAndReservationDate(
            @Param("zoneId") Long zoneId, 
            @Param("spaceId") Long spaceId, 
            @Param("date") LocalDate date);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.isPermanent = false")
    List<ParkingPass> findAllNonPermanent();
    
    @Query("SELECT p FROM ParkingPass p WHERE FUNCTION('DATE', p.validFrom) = CURRENT_DATE AND p.isPermanent = false")
    List<ParkingPass> findReservationsStartingToday();
    
    @Query("SELECT p FROM ParkingPass p WHERE FUNCTION('DATE', p.validUntil) = CURRENT_DATE AND p.isPermanent = false")
    List<ParkingPass> findReservationsEndingToday();
    
    @Query("SELECT p FROM ParkingPass p WHERE p.reservationDate = CURRENT_DATE AND p.isPermanent = false")
    List<ParkingPass> findTodayReservations();
    
    @Query("SELECT p FROM ParkingPass p WHERE p.space.id = :spaceId " +
           "AND p.isPermanent = false " +
           "AND ((p.validFrom <= :validUntil AND p.validUntil >= :validFrom) " +
           "OR (p.reservationDate = :reservationDate))")
    List<ParkingPass> findOverlappingReservations(
            @Param("spaceId") Long spaceId,
            @Param("validFrom") LocalDateTime validFrom,
            @Param("validUntil") LocalDateTime validUntil,
            @Param("reservationDate") LocalDate reservationDate);
    
    @Query("SELECT COUNT(p) FROM ParkingPass p WHERE p.space.id = :spaceId AND p.reservationDate = :date AND p.isPermanent = false")
    Long countBySpaceIdAndReservationDate(@Param("spaceId") Long spaceId, @Param("date") LocalDate date);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.isPermanent = false " +
           "AND p.reservationDate = CURRENT_DATE " +
           "AND ((p.space.status = 'RESERVED') OR (p.space.status = 'OCCUPIED'))")
    List<ParkingPass> findActiveTodayReservations();
    
    @Query("SELECT p FROM ParkingPass p WHERE p.issuedBy.id = :userId " +
           "AND p.reservationDate BETWEEN :startDate AND :endDate " +
           "AND p.isPermanent = false " +
           "ORDER BY p.reservationDate, p.validFrom")
    List<ParkingPass> findByUserIdAndDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.isPermanent = false " +
           "AND p.validFrom <= :currentTime " +
           "AND p.validUntil > :currentTime")
    List<ParkingPass> findCurrentlyActiveReservations(@Param("currentTime") LocalDateTime currentTime);
    
    @Query("SELECT p FROM ParkingPass p WHERE p.isPermanent = false " +
           "AND p.validFrom > :currentTime " +
           "ORDER BY p.validFrom")
    List<ParkingPass> findUpcomingReservations(@Param("currentTime") LocalDateTime currentTime);
}