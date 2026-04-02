package es.backend.controller;

import es.backend.dto.AssistantRequest;
import es.backend.dto.AssistantResponse;
import es.backend.service.AssistantService;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import es.backend.service.FeatureFlagService;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/assistant")
@Slf4j
public class AssistantController {
    private final FeatureFlagService featureFlagService;
    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService, FeatureFlagService featureFlagService) {
        this.assistantService = assistantService;
        this.featureFlagService = featureFlagService;
    }

    private boolean isAdminSegmentUser(String userEmail) {
        if (userEmail == null) return false;

        try {
            boolean subscriptionEnabled = featureFlagService.isFeatureEnabledForUser("chat", userEmail);
            boolean adminSegmentEnabled = featureFlagService.isFeatureEnabledForUser("admin_segment_enabled", userEmail);
            return subscriptionEnabled || adminSegmentEnabled;
        } catch (Exception e) {
            log.error("⚠️ Error checking admin segment for {}: {}", userEmail, e.getMessage());
            return false;
        }
    }

    @PostMapping("/message")
    public ResponseEntity<?> getReply(@RequestBody AssistantRequest request, @AuthenticationPrincipal Jwt jwt) {
        try {
            String userEmail = jwt != null ? jwt.getClaimAsString("email") : null;
            
            boolean chatEnabled = featureFlagService.isFeatureEnabledForUser("chat", userEmail);
            
            if (!chatEnabled) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of(
                            "error", "Chat feature is not available",
                            "feature", "chat",
                            "enabled", false
                        ));
            }

            String reply = assistantService.getAssistantReply(request.getMessage());
            return ResponseEntity.ok(new AssistantResponse(reply));
        } catch (Exception e) {
            log.error("Error processing chat message", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/enabled")
    @PreAuthorize("hasAnyRole('ADMIN', 'SECURITY')")
    public ResponseEntity<?> isChatFeatureEnabled(@AuthenticationPrincipal Jwt jwt) {
        try {
            String userEmail = jwt.getClaimAsString("email");
            boolean enabled = featureFlagService.isFeatureEnabledForUser("chat", userEmail);

            return ResponseEntity.ok(Map.of(
                    "feature", "chat",
                    "enabled", enabled
            ));
        } catch (Exception e) {
            log.error("Error checking chat feature flag", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/status")
    public ResponseEntity<?> getChatStatus(@AuthenticationPrincipal Jwt jwt) {
        try {
            String userEmail = jwt != null ? jwt.getClaimAsString("email") : null;
            boolean enabled = featureFlagService.isFeatureEnabledForUser("chat", userEmail);

            return ResponseEntity.ok(Map.of(
                    "feature", "chat",
                    "enabled", enabled
            ));
        } catch (Exception e) {
            log.error("Error checking chat status", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }
}