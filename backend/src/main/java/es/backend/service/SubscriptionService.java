package es.backend.service;

import es.backend.entity.Subscription;
import es.backend.entity.User;
import es.backend.enums.SubscriptionPlan;
import java.util.List;
import java.util.Optional;

public interface SubscriptionService {
    Subscription createSubscription(User user, SubscriptionPlan plan, Integer durationDays, Double price);
    Optional<Subscription> getUserSubscription(Long userId);
    boolean hasActiveSubscription(Long userId);
    List<Subscription> getExpiredSubscriptions();
    void deactivateSubscription(Long subscriptionId);
    Optional<Subscription> findByUser(User user);
    boolean hasPremiumSubscription(Long userId);
    void deactivateAllSubscriptions();
}