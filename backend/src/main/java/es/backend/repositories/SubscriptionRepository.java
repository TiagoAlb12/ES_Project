package es.backend.repositories;

import es.backend.entity.Subscription;
import es.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    Optional<Subscription> findByUser(User user);
    
    @Query("SELECT s FROM Subscription s WHERE s.user.id = :userId")
    Optional<Subscription> findByUserId(@Param("userId") Long userId);
    
    @Query("SELECT s FROM Subscription s WHERE s.endDate < :currentDate AND s.isActive = true")
    List<Subscription> findExpiredSubscriptions(@Param("currentDate") LocalDateTime currentDate);
    
    @Query("SELECT s FROM Subscription s WHERE s.isActive = true AND s.endDate > :currentDate AND s.plan IN ('PREMIUM', 'ENTERPRISE')")
    List<Subscription> findActivePremiumSubscriptions(@Param("currentDate") LocalDateTime currentDate);
}