package es.backend.controller;

import es.backend.entity.Subscription;
import es.backend.entity.User;
import es.backend.enums.SubscriptionPlan;
import es.backend.service.SubscriptionService;
import es.backend.service.UserService;
import es.backend.utils.StructuredLogger;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Tag(name = "Subscription", description = "Subscription management API")
@RestController
@RequestMapping("/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final UserService userService;

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SubscriptionController.class);

    public SubscriptionController(SubscriptionService subscriptionService,
                                  UserService userService) {
        this.subscriptionService = subscriptionService;
        this.userService = userService;
    }

    @Operation(summary = "Get available subscription plans")
    @GetMapping("/plans")
    public ResponseEntity<?> getSubscriptionPlans(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        log.info("📋 Fetching subscription plans for user: {}", userEmail);

        Map<String, Object> response = new HashMap<>();
        Map<String, Object> plans = new HashMap<>();

        Map<String, Object> premiumPlan = new HashMap<>();
        premiumPlan.put("name", "Premium Plan");
        premiumPlan.put("price", 49.99);
        premiumPlan.put("durationDays", 30);
        premiumPlan.put("available", true);
        premiumPlan.put("features", Arrays.asList(
                "All Basic features",
                "Priority parking spots",
                "Premium vehicle coverage",
                "Free cancellations",
                "Permanent parking spaces",
                "Up to 5 vehicles",
                "Premium support"
        ));
        plans.put("PREMIUM", premiumPlan);

        response.put("plans", plans);
        response.put("user_email", userEmail);
        response.put("service_available", true);

        log.info("✅ Successfully returned subscription plans for user: {}", userEmail);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Get user's current subscription")
    @GetMapping("/my-subscription")
    public ResponseEntity<?> getMySubscription(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        log.info("🔍 Fetching current subscription for user: {}", userEmail);

        User user = userService.syncUserFromKeycloak(jwt);
        Optional<Subscription> subscription = subscriptionService.getUserSubscription(user.getId());

        if (subscription.isPresent()) {
            log.info("✅ Found active subscription for user: {}", userEmail);
            return ResponseEntity.ok(subscription.get());
        } else {
            log.info("ℹ️ No active subscription found for user: {}", userEmail);
            return ResponseEntity.ok().body(Map.of("message", "No active subscription"));
        }
    }

    @Operation(summary = "Purchase subscription")
    @PostMapping("/purchase")
    public ResponseEntity<?> purchaseSubscription(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody SubscriptionPurchaseRequest request) {

        String userEmail = jwt.getClaimAsString("email");
        
        StructuredLogger.builder(log)
                .event("subscription_purchase_started")
                .add("user_email", userEmail)
                .add("plan", request.getPlan().toString())
                .add("duration_days", request.getDurationDays())
                .amount(request.getPrice())
                .info("Processing subscription purchase");

        User user = userService.syncUserFromKeycloak(jwt);

        try {
            long startTime = System.currentTimeMillis();
            
            Subscription subscription = subscriptionService.createSubscription(
                    user,
                    request.getPlan(),
                    request.getDurationDays(),
                    request.getPrice()
            );
            
            long duration = System.currentTimeMillis() - startTime;

            StructuredLogger.builder(log)
                    .event("subscription_purchase_success")
                    .userId(user.getId())
                    .add("user_email", userEmail)
                    .add("plan", request.getPlan().toString())
                    .add("subscription_id", subscription.getId())
                    .add("expires_at", subscription.getEndDate().toString())
                    .duration(duration)
                    .add("status", "SUCCESS")
                    .info("Subscription activated successfully");

            return ResponseEntity.ok(Map.of(
                    "status", "SUCCESS",
                    "message", "Subscription activated successfully",
                    "subscription", subscription,
                    "expires", subscription.getEndDate(),
                    "user_email", userEmail
            ));
        } catch (Exception e) {
            StructuredLogger.builder(log)
                    .event("subscription_purchase_failed")
                    .userId(user.getId())
                    .add("user_email", userEmail)
                    .add("plan", request.getPlan().toString())
                    .add("status", "ERROR")
                    .errorCode("SUBSCRIPTION_ERROR")
                    .error("Failed to activate subscription", e);
            
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "ERROR",
                    "message", "Failed to activate subscription: " + e.getMessage(),
                    "user_email", userEmail
            ));
        }
    }

    @Operation(summary = "Check if user has active subscription")
    @GetMapping("/check-active")
    public ResponseEntity<?> checkActiveSubscription(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        log.info("🔍 Checking active subscription for user: {}", userEmail);

        User user = userService.syncUserFromKeycloak(jwt);
        boolean hasActive = subscriptionService.hasActiveSubscription(user.getId());
        boolean hasPremium = subscriptionService.hasPremiumSubscription(user.getId());

        Optional<Subscription> subscription = subscriptionService.getUserSubscription(user.getId());
        Map<String, Object> response = new HashMap<>();
        response.put("hasActiveSubscription", hasActive);
        response.put("hasPremiumSubscription", hasPremium);
        response.put("user_email", userEmail);
        response.put("subscription_enabled", true);
        response.put("service_available", true);
        
        subscription.ifPresent(s -> response.put("subscription", s));

        log.info("📊 Subscription check result for user {}: active={}, premium={}", 
                userEmail, hasActive, hasPremium);
        
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Cancel subscription")
    @PostMapping("/cancel")
    public ResponseEntity<?> cancelSubscription(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        
        StructuredLogger.builder(log)
                .event("subscription_cancel_requested")
                .add("user_email", userEmail)
                .info("Processing subscription cancellation");

        User user = userService.syncUserFromKeycloak(jwt);
        Optional<Subscription> subscription = subscriptionService.getUserSubscription(user.getId());

        if (subscription.isPresent()) {
            subscriptionService.deactivateSubscription(subscription.get().getId());
            
            StructuredLogger.builder(log)
                    .event("subscription_cancelled")
                    .userId(user.getId())
                    .add("user_email", userEmail)
                    .add("subscription_id", subscription.get().getId())
                    .add("status", "SUCCESS")
                    .info("Subscription cancelled successfully");

            return ResponseEntity.ok(Map.of(
                    "message", "Subscription cancelled successfully",
                    "user_email", userEmail
            ));
        } else {
            StructuredLogger.builder(log)
                    .event("subscription_cancel_failed")
                    .userId(user.getId())
                    .add("user_email", userEmail)
                    .add("reason", "no_active_subscription")
                    .add("status", "ERROR")
                    .warn("No active subscription found for cancellation");
            
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "No active subscription found",
                    "user_email", userEmail
            ));
        }
    }

    @Operation(summary = "Check subscription service status")
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getSubscriptionStatus(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        log.info("🔧 Checking subscription service status for user: {}", userEmail);

        Map<String, Object> status = new HashMap<>();
        status.put("serviceEnabled", true);
        status.put("user_email", userEmail);
        status.put("service_available", true);
        status.put("message", "Subscription service is available for your account");

        log.info("✅ Subscription service status: AVAILABLE for user: {}", userEmail);
        return ResponseEntity.ok(status);
    }

    @Operation(summary = "Get service information")
    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> getServiceInfo(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        
        Map<String, Object> info = new HashMap<>();
        info.put("service", "Premium Parking Subscription");
        info.put("status", "ACTIVE");
        info.put("available", true);
        info.put("user_email", userEmail);
        info.put("features", Arrays.asList(
            "Premium subscription management",
            "Permanent parking spaces",
            "Priority access",
            "Multiple vehicle support"
        ));

        return ResponseEntity.ok(info);
    }

    @GetMapping("/enabled")
    public ResponseEntity<?> isGateFeatureEnabled(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        return ResponseEntity.ok(Map.of(
                "feature", "subscription_enabled",
                "enabled", true
        ));
    }

    public static class SubscriptionPurchaseRequest {
        private SubscriptionPlan plan;
        private Integer durationDays;
        private Double price;

        public SubscriptionPlan getPlan() { return plan; }
        public void setPlan(SubscriptionPlan plan) { this.plan = plan; }

        public Integer getDurationDays() { return durationDays; }
        public void setDurationDays(Integer durationDays) { this.durationDays = durationDays; }

        public Double getPrice() { return price; }
        public void setPrice(Double price) { this.price = price; }
    }
}