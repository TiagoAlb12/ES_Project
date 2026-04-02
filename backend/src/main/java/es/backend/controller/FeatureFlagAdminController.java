package es.backend.controller;

import es.backend.dto.SetTraitRequest;
import es.backend.service.FeatureFlagService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/admin/feature-flags")
@PreAuthorize("hasRole('ADMIN')")
public class FeatureFlagAdminController {

    private static final Logger log = LoggerFactory.getLogger(FeatureFlagAdminController.class);

    @Autowired
    private FeatureFlagService featureFlagService;

   
    private boolean isAdminSegmentUser(String userEmail) {
        return featureFlagService.isFeatureEnabledForUser("subscription_enabled", userEmail);
    }

    @GetMapping("/test")
    public ResponseEntity<Map<String, Object>> testFlagsmith(@AuthenticationPrincipal Jwt jwt) {
        Map<String, Object> result = new HashMap<>();
        String userEmail = jwt.getClaimAsString("email");
        
        try {
            result.put("subscription_enabled", featureFlagService.isFeatureEnabledForUser("subscription_enabled", userEmail));
            result.put("permanant_space", featureFlagService.isFeatureEnabledForUser("permanant_space", userEmail));
            result.put("premium_features", featureFlagService.isFeatureEnabledForUser("premium_features", userEmail));
            
            String testUser = "test-user-" + System.currentTimeMillis();
            result.put("test_user_features", featureFlagService.getAllUserFeatures(testUser));
            
            result.put("current_user", userEmail);
            result.put("is_admin_segment_user", isAdminSegmentUser(userEmail));
            result.put("status", "success");
        } catch (Exception e) {
            result.put("status", "error");
            result.put("error", e.getMessage());
            log.error("Flagsmith test failed", e);
        }
        
        return ResponseEntity.ok(result);
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<Map<String, Object>> getUserFlags(@PathVariable String userId) {
        Map<String, Object> userFlags = featureFlagService.getAllUserFeatures(userId);
        
        Map<String, Object> result = new HashMap<>();
        result.put("features", userFlags);
        result.put("user_id", userId);
        
        return ResponseEntity.ok(result);
    }

    @PostMapping("/user/{userId}/trait")
    public ResponseEntity<?> setUserTrait(@PathVariable String userId,
                                         @RequestBody SetTraitRequest request) {
        featureFlagService.setUserTrait(userId, request.getTraitKey(), request.getTraitValue());
        return ResponseEntity.ok(Map.of(
            "status", "trait_set", 
            "user_id", userId,
            "trait_key", request.getTraitKey(),
            "trait_value", request.getTraitValue()
        ));
    }

    @GetMapping("/permanent-space/status")
    public ResponseEntity<Map<String, Object>> getPermanentSpaceStatus(@AuthenticationPrincipal Jwt jwt) {
        Map<String, Object> result = new HashMap<>();
        String userEmail = jwt.getClaimAsString("email");

        try {
            boolean isEnabled = isAdminSegmentUser(userEmail);
            String featureValue = featureFlagService.getFeatureValueForUser("permanant_space", userEmail);

            result.put("feature_enabled", isEnabled);
            result.put("feature_value", featureValue);
            result.put("feature_name", "permanant_space");
            result.put("user_email", userEmail);
            result.put("is_admin_segment_user", isEnabled);
            result.put("description", "Controls whether permanent parking space reservations are available");
            result.put("note", "Using unified admin access check via subscription_enabled");
            result.put("status", "success");

        } catch (Exception e) {
            log.error("Error getting permanent space status", e);
            result.put("status", "error");
            result.put("error", e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping("/permanent-space/user/{userId}")
    public ResponseEntity<Map<String, Object>> getPermanentSpaceForUser(@PathVariable String userId) {
        Map<String, Object> result = new HashMap<>();
        
        boolean isEnabledForUser = featureFlagService.isFeatureEnabledForUser("permanant_space", userId);
        String featureValueForUser = featureFlagService.getFeatureValueForUser("permanant_space", userId);
        Map<String, Object> allUserFeatures = featureFlagService.getAllUserFeatures(userId);
        
        result.put("user_id", userId);
        result.put("permanant_space_enabled", isEnabledForUser);
        result.put("permanant_space_value", featureValueForUser);
        result.put("all_user_features", allUserFeatures);
        
        return ResponseEntity.ok(result);
    }

    @GetMapping("/debug/admin-access")
    public ResponseEntity<Map<String, Object>> debugAdminAccess(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        
        Map<String, Object> debugInfo = new HashMap<>();
        debugInfo.put("user_email", userEmail);
        debugInfo.put("is_admin@gmail.com", "admin@gmail.com".equals(userEmail));
        
        boolean subscriptionEnabled = featureFlagService.isFeatureEnabledForUser("subscription_enabled", userEmail);
        boolean permanentSpaceEnabled = featureFlagService.isFeatureEnabledForUser("permanant_space", userEmail);
        
        debugInfo.put("subscription_enabled", subscriptionEnabled);
        debugInfo.put("permanant_space", permanentSpaceEnabled);
        debugInfo.put("has_full_admin_access", subscriptionEnabled && permanentSpaceEnabled);
        debugInfo.put("isAdminSegmentUser", isAdminSegmentUser(userEmail));
        
        Map<String, Object> allFeatures = featureFlagService.getAllUserFeatures(userEmail);
        debugInfo.put("all_features", allFeatures);
        
        return ResponseEntity.ok(debugInfo);
    }
}