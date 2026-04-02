package es.backend.service.impl;

import org.springframework.transaction.annotation.Transactional;
import es.backend.entity.ParkingPass;
import es.backend.entity.ParkingSpace;
import es.backend.entity.Subscription;
import es.backend.entity.User;
import es.backend.enums.ParkingStatus;
import es.backend.enums.SubscriptionPlan;
import es.backend.repositories.ParkingPassRepository;
import es.backend.repositories.SubscriptionRepository;
import es.backend.service.ParkingSpaceService;
import es.backend.service.SubscriptionService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class SubscriptionServiceImpl implements SubscriptionService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionServiceImpl.class);
    
    private final SubscriptionRepository subscriptionRepository;
    private final ParkingPassRepository parkingPassRepository;
    private final ParkingSpaceService parkingSpaceService;
    private final Tracer tracer;

    public SubscriptionServiceImpl(
            SubscriptionRepository subscriptionRepository,
            ParkingPassRepository parkingPassRepository,
            ParkingSpaceService parkingSpaceService,
            Tracer tracer
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.parkingPassRepository = parkingPassRepository;
        this.parkingSpaceService = parkingSpaceService;
        this.tracer = tracer;
    }

    @Override
    @Transactional
    public Subscription createSubscription(User user, SubscriptionPlan plan, Integer durationDays, Double price) {
        Span span = tracer.spanBuilder("SubscriptionService.createSubscription").startSpan();
        try {
            span.setAttribute("user.id", user != null ? user.getId() : null);
            span.setAttribute("subscription.plan", plan.name());
            span.setAttribute("subscription.duration_days", durationDays);
            span.setAttribute("subscription.price", price);

            Optional<Subscription> existingOpt = subscriptionRepository.findByUser(user);

            Subscription result;
            if (existingOpt.isPresent() && Boolean.TRUE.equals(existingOpt.get().getIsActive())) {
                Subscription existing = existingOpt.get();
                log.info("🔄 Renewing existing ACTIVE subscription for user {}: Current end date: {}", 
                    user.getId(), existing.getEndDate());
                
                existing.setPlan(plan);
              
                existing.setDurationDays(durationDays);
                
                LocalDateTime baseDate = existing.getEndDate();
                if (baseDate == null || baseDate.isBefore(LocalDateTime.now())) {
                    log.info("⚠️ Subscription expired or no end date, starting from now");
                    baseDate = LocalDateTime.now();
                } else {
                    log.info("✅ Extending from current end date: {}", baseDate);
                }
                LocalDateTime newEndDate = baseDate.plusDays(durationDays);
                existing.setEndDate(newEndDate);
                
                log.info("📅 New subscription end date: {} (added {} days)", newEndDate, durationDays);
                
                existing.setPrice(price);
                existing.setIsActive(true);
                result = subscriptionRepository.save(existing);
                log.info("💾 Subscription saved successfully with ID: {}", result.getId());
            } else {
                if (existingOpt.isPresent()) {
                    log.info("🆕 Creating NEW subscription for user {} (previous subscription was cancelled)", user.getId());
                } else {
                    log.info("🆕 Creating NEW subscription for user {} (first time)", user.getId());
                }
                
                LocalDateTime startDate = LocalDateTime.now();
                LocalDateTime endDate = startDate.plusDays(durationDays);
                log.info("📅 New subscription period: {} to {} ({} days)", startDate, endDate, durationDays);
                
                if (existingOpt.isPresent()) {
                    Subscription existing = existingOpt.get();
                    existing.setPlan(plan);
                    existing.setStartDate(startDate);
                    existing.setEndDate(endDate);
                    existing.setDurationDays(durationDays);
                    existing.setPrice(price);
                    existing.setIsActive(true);
                    result = subscriptionRepository.save(existing);
                    log.info("💾 Reactivated cancelled subscription with ID: {}", result.getId());
                } else {
                    Subscription subscription = Subscription.builder()
                            .user(user)
                            .plan(plan)
                            .startDate(startDate)
                            .endDate(endDate)
                            .isActive(true)
                            .price(price)
                            .durationDays(durationDays)
                            .build();
                    result = subscriptionRepository.save(subscription);
                    log.info("💾 New subscription created with ID: {}", result.getId());
                }
            }

            span.setAttribute("subscription.id", result.getId());
            return result;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error creating subscription");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<Subscription> getUserSubscription(Long userId) {
        Span span = tracer.spanBuilder("SubscriptionService.getUserSubscription").startSpan();
        try {
            span.setAttribute("user.id", userId);
            return subscriptionRepository.findByUserId(userId);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error getting user subscription");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public boolean hasActiveSubscription(Long userId) {
        Span span = tracer.spanBuilder("SubscriptionService.hasActiveSubscription").startSpan();
        try {
            span.setAttribute("user.id", userId);
            Optional<Subscription> subscription = subscriptionRepository.findByUserId(userId);
            boolean active = subscription.map(sub ->
                    sub.getIsActive() && sub.getEndDate().isAfter(LocalDateTime.now())
            ).orElse(false);
            span.setAttribute("subscription.active", active);
            return active;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error checking active subscription");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public boolean hasPremiumSubscription(Long userId) {
        Span span = tracer.spanBuilder("SubscriptionService.hasPremiumSubscription").startSpan();
        try {
            span.setAttribute("user.id", userId);
            Optional<Subscription> subscription = subscriptionRepository.findByUserId(userId);
            boolean premium = subscription.map(sub ->
                    sub.getIsActive() &&
                            sub.getEndDate().isAfter(LocalDateTime.now()) &&
                            (sub.getPlan() == SubscriptionPlan.PREMIUM || sub.getPlan() == SubscriptionPlan.ENTERPRISE)
            ).orElse(false);
            span.setAttribute("subscription.premium", premium);
            return premium;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error checking premium subscription");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public List<Subscription> getExpiredSubscriptions() {
        Span span = tracer.spanBuilder("SubscriptionService.getExpiredSubscriptions").startSpan();
        try {
            List<Subscription> expired = subscriptionRepository.findExpiredSubscriptions(LocalDateTime.now());
            span.setAttribute("subscriptions.expired_count", expired.size());
            return expired;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching expired subscriptions");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public void deactivateSubscription(Long subscriptionId) {
        Span span = tracer.spanBuilder("SubscriptionService.deactivateSubscription").startSpan();
        try {
            span.setAttribute("subscription.id", subscriptionId);
            subscriptionRepository.findById(subscriptionId).ifPresent(subscription -> {
                subscription.setIsActive(false);
                subscriptionRepository.save(subscription);
                User user = subscription.getUser();

                List<ParkingPass> permanentPasses =
                        parkingPassRepository.findByIssuedByIdAndIsPermanent(user.getId(), true);

                for (ParkingPass pass : permanentPasses) {
                    ParkingSpace space = pass.getSpace();
                    if (space != null) {
                        parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.FREE);
                    }
                    parkingPassRepository.delete(pass);
                }
            });
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error deactivating subscription");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<Subscription> findByUser(User user) {
        Span span = tracer.spanBuilder("SubscriptionService.findByUser").startSpan();
        try {
            span.setAttribute("user.id", user != null ? user.getId() : null);
            return subscriptionRepository.findByUser(user);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error finding subscription by user");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    @Transactional
    public void deactivateAllSubscriptions() {
        Span span = tracer.spanBuilder("SubscriptionService.deactivateAllSubscriptions").startSpan();
        try {
            List<Subscription> subscriptions = subscriptionRepository.findAll();
            span.setAttribute("subscriptions.count", subscriptions.size());

            for (Subscription subscription : subscriptions) {
                if (Boolean.TRUE.equals(subscription.getIsActive())) {
                    subscription.setIsActive(false);
                    subscriptionRepository.save(subscription);
                    User user = subscription.getUser();

                    List<ParkingPass> permanentPasses = parkingPassRepository
                            .findByIssuedByIdAndIsPermanent(user.getId(), true);

                    for (ParkingPass pass : permanentPasses) {
                        ParkingSpace space = pass.getSpace();
                        if (space != null) {
                            parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.FREE);
                        }
                        parkingPassRepository.delete(pass);
                    }
                }
            }
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error deactivating all subscriptions");
            throw e;
        } finally {
            span.end();
        }
    }
}
