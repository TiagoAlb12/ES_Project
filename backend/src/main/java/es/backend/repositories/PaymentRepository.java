package es.backend.repositories;

import es.backend.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    
    @Query("SELECT p FROM Payment p WHERE p.user.id = :userId ORDER BY p.timestamp DESC")
    List<Payment> findByUserIdOrderByTimestampDesc(@Param("userId") Long userId);
    
    Optional<Payment> findByTransactionId(String transactionId);
    
    @Query("SELECT p FROM Payment p WHERE p.zoneName = :zoneName")
    List<Payment> findByZoneName(@Param("zoneName") String zoneName);
    
    @Query("SELECT p FROM Payment p WHERE p.timestamp BETWEEN :startDate AND :endDate")
    List<Payment> findByTimestampBetween(@Param("startDate") LocalDateTime startDate, 
                                       @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT p FROM Payment p WHERE p.zoneName = :zoneName AND p.timestamp BETWEEN :startDate AND :endDate")
    List<Payment> findByZoneNameAndTimestampBetween(@Param("zoneName") String zoneName,
                                                   @Param("startDate") LocalDateTime startDate,
                                                   @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.zoneName = :zoneName AND p.timestamp BETWEEN :startDate AND :endDate")
    BigDecimal sumAmountByZoneAndPeriod(@Param("zoneName") String zoneName,
                                       @Param("startDate") LocalDateTime startDate,
                                       @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT COUNT(p) FROM Payment p WHERE p.zoneName = :zoneName AND p.timestamp BETWEEN :startDate AND :endDate")
    Long countByZoneAndPeriod(@Param("zoneName") String zoneName,
                             @Param("startDate") LocalDateTime startDate,
                             @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT p.zoneName, SUM(p.amount) FROM Payment p WHERE p.timestamp BETWEEN :startDate AND :endDate GROUP BY p.zoneName")
    List<Object[]> getRevenueByZoneForPeriod(@Param("startDate") LocalDateTime startDate,
                                           @Param("endDate") LocalDateTime endDate);
}