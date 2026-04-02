package es.backend.controller;

import es.backend.entity.GateLog;
import es.backend.enums.ActionType;
import es.backend.service.GateLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/gate")
@Slf4j
public class GateController {

    private final GateLogService gateLogService;

    public GateController(GateLogService gateLogService) {
        this.gateLogService = gateLogService;
    }

    @PostMapping("/manual-open")
    @PreAuthorize("hasAnyRole('ADMIN', 'SECURITY')")
    public ResponseEntity<?> manualGateOpen(@AuthenticationPrincipal Jwt jwt, @RequestBody Map<String, Object> request, 
                                           Authentication authentication) {
        try {
            String userEmail = jwt.getClaimAsString("email");

            Long parkingZoneId = Long.parseLong(request.get("parkingZoneId").toString());
            String reason = request.getOrDefault("reason", "Manual override").toString();
            String username = authentication.getName();
            
            log.info("Manual gate open requested by {} for zone {}", username, parkingZoneId);
            
            GateLog gateLog = gateLogService.logManualOpen(parkingZoneId, username, reason);
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Gate opened manually",
                "log", gateLog != null ? gateLog : Map.of()
            ));
            
        } catch (Exception e) {
            log.error("Error processing manual gate open", e);
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "error", e.getMessage()
            ));
        }
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SECURITY')")
    public ResponseEntity<?> getGateLogs(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Long parkingZoneId,
            @RequestParam(required = false) ActionType actionType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) String licensePlate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        
        try {
            String userEmail = jwt.getClaimAsString("email");

            Pageable pageable = PageRequest.of(page, size, Sort.by("timestamp").descending());
            
            Page<GateLog> logs = gateLogService.getGateLogs(
                parkingZoneId, 
                actionType, 
                startDate, 
                endDate, 
                licensePlate, 
                pageable
            );
            
            return ResponseEntity.ok(Map.of(
                "content", logs.getContent(),
                "totalElements", logs.getTotalElements(),
                "totalPages", logs.getTotalPages(),
                "currentPage", logs.getNumber(),
                "size", logs.getSize()
            ));
            
        } catch (Exception e) {
            log.error("Error fetching gate logs", e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", e.getMessage()
            ));
        }
    }

    @GetMapping("/enabled")
    @PreAuthorize("hasAnyRole('ADMIN', 'SECURITY')")
    public ResponseEntity<?> isGateFeatureEnabled(@AuthenticationPrincipal Jwt jwt) {
        try {
            String userEmail = jwt.getClaimAsString("email");
            return ResponseEntity.ok(Map.of(
                    "feature", "gate",
                    "enabled", true
            ));
        } catch (Exception e) {
            log.error("Error checking gate feature", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }
}