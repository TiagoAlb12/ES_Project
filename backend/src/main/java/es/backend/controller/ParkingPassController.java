package es.backend.controller;

import es.backend.dto.*;
import es.backend.entity.ParkingPass;
import es.backend.entity.ParkingSpace;
import es.backend.entity.ParkingZone;
import es.backend.repositories.ParkingPassRepository;
import es.backend.entity.Vehicle;
import es.backend.entity.User;
import es.backend.enums.ParkingStatus;
import es.backend.enums.SubscriptionPlan;
import es.backend.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.security.PermitAll;
import java.time.LocalTime;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.Map;

@Tag(name = "ParkingPass", description = "Parking Pass management API")
@RestController
@RequestMapping("/parkingpass")
public class ParkingPassController {

    private final ParkingPassService parkingPassService;
    private final VehicleService vehicleService;
    private final ParkingZoneService parkingZoneService;
    private final ParkingSpaceService parkingSpaceService;
    private final UserService userService;
    private final SubscriptionService subscriptionService;
    private final GateLogService gateLogService;
    private final ParkingPassRepository parkingPassRepository;

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ParkingPassController.class);

    public ParkingPassController(
            ParkingPassService parkingPassService,
            VehicleService vehicleService,
            ParkingZoneService parkingZoneService,
            ParkingSpaceService parkingSpaceService,
            UserService userService,
            SubscriptionService subscriptionService,
            GateLogService gateLogService,
            ParkingPassRepository parkingPassRepository) {
        this.parkingPassService = parkingPassService;
        this.vehicleService = vehicleService;
        this.parkingZoneService = parkingZoneService;
        this.parkingSpaceService = parkingSpaceService;
        this.userService = userService;
        this.subscriptionService = subscriptionService;
        this.gateLogService = gateLogService;
        this.parkingPassRepository = parkingPassRepository;
    }

    // ================= Permanent Parking Pass Endpoints =================

    @Operation(summary = "Create permanent parking pass for premium users", responses = {
            @ApiResponse(responseCode = "200", description = "Permanent parking pass created successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request or user doesn't have premium subscription"),
            @ApiResponse(responseCode = "404", description = "Vehicle, zone or space not found"),
            @ApiResponse(responseCode = "409", description = "Space is not available or already has permanent reservation")
    })
    @PostMapping("/permanent")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> createPermanentParkingPass(
            @RequestBody PermanentParkingPassRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String userEmail = jwt.getClaimAsString("email");
        log.info("🔐 Attempting to create permanent parking pass for user: {}", userEmail);

        Optional<Vehicle> vehicleOpt = vehicleService.getVehicleById(request.getVehicleId());
        Optional<ParkingZone> zoneOpt = parkingZoneService.getParkingZoneById(request.getZoneId());
        Optional<ParkingSpace> spaceOpt = parkingSpaceService.getParkingSpaceById(request.getSpaceId());

        if (vehicleOpt.isEmpty() || zoneOpt.isEmpty() || spaceOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        ParkingSpace space = spaceOpt.get();

        if (space.getStatus() == ParkingStatus.OCCUPIED) {
            return ResponseEntity.status(409).body(Map.of(
                    "status", "OCCUPIED",
                    "message", "Space is currently occupied"
            ));
        }

        // IMPORTANT: Check if space is truly available for permanent reservation
        // For permanent reservations, we need to ensure:
        // 1. The space doesn't have any existing permanent reservations
        // 2. The space doesn't have any reservations for today or future dates
        
        // Check if space already has a permanent reservation
        List<ParkingPass> existingPermanentReservations = parkingPassRepository.findBySpaceIdAndIsPermanent(space.getId(), true);
        if (!existingPermanentReservations.isEmpty()) {
            return ResponseEntity.status(409).body(Map.of(
                "status", "SPACE_ALREADY_PERMANENT",
                "message", "Space already has a permanent reservation"
            ));
        }
        
        // Check if space has any reservations for today or future dates
        LocalDate today = LocalDate.now();
        List<ParkingPass> existingReservations = parkingPassRepository.findBySpaceIdAndReservationDateGreaterThanEqual(
            space.getId(), today
        );
        
        if (!existingReservations.isEmpty()) {
            // Space has existing reservations - check if we can override them
            boolean canOverride = true;
            List<Long> conflictingReservationIds = new ArrayList<>();
            
            for (ParkingPass existingRes : existingReservations) {
                if (!existingRes.getIsPermanent()) {
                    conflictingReservationIds.add(existingRes.getId());
                    // If any reservation is for today and already active, cannot override
                    if (existingRes.getReservationDate().equals(today) && 
                        existingRes.getValidFrom().isBefore(LocalDateTime.now())) {
                        canOverride = false;
                        break;
                    }
                }
            }
            
            if (!canOverride) {
                return ResponseEntity.status(409).body(Map.of(
                    "status", "SPACE_HAS_ACTIVE_RESERVATION",
                    "message", "Space has active reservations that cannot be overridden"
                ));
            }
            
            // Delete conflicting reservations (admin override)
            if (!conflictingReservationIds.isEmpty()) {
                log.info("⚠️ Deleting {} conflicting reservations for permanent assignment", conflictingReservationIds.size());
                for (Long reservationId : conflictingReservationIds) {
                    parkingPassService.deleteParkingPass(reservationId);
                }
            }
        }

        User user = vehicleOpt.get().getOwner();
        boolean hasPremiumSubscription = subscriptionService.hasActiveSubscription(user.getId()) &&
                user.getSubscription() != null &&
                (user.getSubscription().getPlan() == SubscriptionPlan.PREMIUM ||
                        user.getSubscription().getPlan() == SubscriptionPlan.ENTERPRISE);

        if (!hasPremiumSubscription) {
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "SUBSCRIPTION_REQUIRED",
                    "message", "User does not have active premium subscription",
                    "user_id", user.getId()
            ));
        }

        // IMPORTANT: Set space to RESERVED for permanent reservation
        // This should override any current status
        space.setStatus(ParkingStatus.RESERVED);
        parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.RESERVED);
        
        log.info("✅ Permanent space {} marked as RESERVED for user {}", space.getId(), user.getEmail());

        ParkingPass parkingPass = ParkingPass.builder()
                .vehicle(vehicleOpt.get())
                .zone(zoneOpt.get())
                .space(space)
                .issuedBy(user)
                .validFrom(request.getValidFrom() != null ? request.getValidFrom() : LocalDateTime.now())
                .validUntil(LocalDateTime.now().plusYears(100)) // Permanent - far future
                .isPermanent(true)
                .reservationDate(LocalDate.now()) // Set today's date, but it's permanent
                .build();

        ParkingPass created = parkingPassService.createParkingPass(parkingPass);

        log.info("✅ Permanent parking pass created successfully for user: {}", user.getEmail());
        Map<String, Object> response = new HashMap<>();
        response.put("status", "SUCCESS");
        response.put("message", "Permanent parking pass created successfully");
        response.put("parking_pass", created);
        response.put("user_email", user.getEmail());
        response.put("space_status", "RESERVED");

        return ResponseEntity.ok(response);
    }


    @Operation(summary = "Get permanent reservations by user ID")
    @GetMapping("/user/{userId}/permanent")
    @PreAuthorize("hasRole('ADMIN') or @userService.isCurrentUser(#userId, authentication)")
    public ResponseEntity<?> getPermanentReservationsByUser(@PathVariable Long userId, @AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        log.info("🔐 Attempting to get permanent reservations for user: {}", userEmail);

        List<ParkingPass> permanentPasses = parkingPassService.getPermanentReservationsByUser(userId);
        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "permanent_reservations", permanentPasses,
                "count", permanentPasses.size(),
                "user_id", userId
        ));
    }

    @Operation(summary = "Get all permanent reservations")
    @GetMapping("/permanent")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getAllPermanentReservations(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        log.info("🔐 Attempting to get all permanent reservations for user: {}", userEmail);

        List<ParkingPass> permanentPasses = parkingPassService.getAllPermanentReservations();
        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "permanent_reservations", permanentPasses,
                "count", permanentPasses.size(),
                "user_email", userEmail
        ));
    }

    @Operation(summary = "Cancel permanent reservation")
    @DeleteMapping("/permanent/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> cancelPermanentReservation(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");
        log.info("🔐 Attempting to cancel permanent reservation for user: {}", userEmail);

        Optional<ParkingPass> passOpt = parkingPassService.getParkingPassById(id);
        if (passOpt.isEmpty() || !passOpt.get().getIsPermanent()) {
            return ResponseEntity.notFound().build();
        }

        ParkingPass pass = passOpt.get();

        if (pass.getSpace() != null) {
            pass.getSpace().setStatus(ParkingStatus.FREE);
            parkingSpaceService.updateParkingSpaceStatus(pass.getSpace().getId(), ParkingStatus.FREE);
            log.info("✅ Permanent space {} released and marked as FREE", pass.getSpace().getId());
        }

        parkingPassService.deleteParkingPass(id);
        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "message", "Permanent reservation cancelled successfully",
                "reservation_id", id,
                "user_email", userEmail
        ));
    }

    // ================= Standard Parking Pass Endpoints =================

    @PostMapping("/vehicle/{vehicleId}/zone/{zoneId}")
    public ResponseEntity<?> createParkingPass(
            @PathVariable Long vehicleId,
            @PathVariable Long zoneId,
            @RequestBody ParkingPass parkingPass,
            @AuthenticationPrincipal Jwt jwt) {
    
        Optional<Vehicle> vehicleOpt = vehicleService.getVehicleById(vehicleId);
        Optional<ParkingZone> zoneOpt = parkingZoneService.getParkingZoneById(zoneId);
    
        if (vehicleOpt.isEmpty() || zoneOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
    
        ParkingZone zone = zoneOpt.get();
        
        // Validate reservation time against parking zone hours
        ResponseEntity<?> validationResponse = validateReservationTime(parkingPass.getValidFrom(), zone);
        if (validationResponse != null) {
            return validationResponse;
        }
        
        // Set validUntil based on parking zone closing time
        if (parkingPass.getValidUntil() == null) {
            LocalDateTime validFrom = parkingPass.getValidFrom();
            LocalDate reservationDate = validFrom.toLocalDate();
            
            // Get zone closing time
            LocalTime closingTime = null;
            if (zone.getCloseTime() != null) {
                try {
                    closingTime = LocalTime.parse(zone.getCloseTime());
                } catch (DateTimeParseException e) {
                    log.warn("Invalid close time format for zone {}: {}", zone.getId(), zone.getCloseTime());
                }
            }
            
            // If no closing time or invalid, use end of day
            if (closingTime == null) {
                parkingPass.setValidUntil(reservationDate.atTime(23, 59, 59));
            } else {
                // Use zone closing time
                parkingPass.setValidUntil(LocalDateTime.of(reservationDate, closingTime));
                
                // Handle overnight parking
                if (zone.getOpenTime() != null) {
                    try {
                        LocalTime openTime = LocalTime.parse(zone.getOpenTime());
                        if (closingTime.isBefore(openTime)) {
                            // Overnight parking - closing time is next day
                            parkingPass.setValidUntil(LocalDateTime.of(reservationDate.plusDays(1), closingTime));
                        }
                    } catch (DateTimeParseException e) {
                        // If open time is invalid, use same day closing
                    }
                }
            }
        }
    
        parkingPass.setVehicle(vehicleOpt.get());
        parkingPass.setZone(zoneOpt.get());
        parkingPass.setIssuedBy(vehicleOpt.get().getOwner());
        parkingPass.setIsPermanent(false);
        parkingPass.setReservationDate(parkingPass.getValidFrom().toLocalDate());
    
        try {
            ParkingPass created = parkingPassService.createParkingPass(parkingPass);
            return ResponseEntity.ok(created);
        } catch (RuntimeException e) {
            if (e.getMessage().contains("Space is already reserved")) {
                return ResponseEntity.status(409).body(Map.of(
                    "error", "Space is already reserved for this date",
                    "message", e.getMessage()
                ));
            }
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Failed to create reservation",
                "message", e.getMessage()
            ));
        }
    }

    @Operation(summary = "Get all ParkingPasses for current user", responses = {
        @ApiResponse(responseCode = "200", description = "List of user's ParkingPasses retrieved successfully"),
        @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @GetMapping
    public ResponseEntity<List<ParkingPassDTO>> getAllParkingPasses(
            @AuthenticationPrincipal Jwt jwt) {
        
        log.info("🔐 Getting parking passes for user, JWT present: {}", jwt != null);
        
        if (jwt == null) {
            log.error("❌ JWT is null!");
            return ResponseEntity.status(401).build();
        }
        
        try {
            User currentUser = userService.syncUserFromKeycloak(jwt);
            log.info("🔐 Current user ID: {}", currentUser.getId());
            
            List<ParkingPass> userPasses = parkingPassService.getParkingPassesByUser(currentUser.getId());
            log.info("🔐 Found {} parking passes", userPasses.size());
            
            // Convert to DTOs
            List<ParkingPassDTO> dtos = userPasses.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
            
            return ResponseEntity.ok(dtos);
        } catch (Exception e) {
            log.error("❌ Error getting parking passes", e);
            return ResponseEntity.status(500).build();
        }
    }

    private ParkingPassDTO convertToDTO(ParkingPass pass) {
        return ParkingPassDTO.builder()
            .id(pass.getId())
            .vehicle(pass.getVehicle() != null ? ParkingPassDTO.VehicleDTO.builder()
                .id(pass.getVehicle().getId())
                .licensePlate(pass.getVehicle().getLicensePlate())
                .make(pass.getVehicle().getMake())
                .model(pass.getVehicle().getModel())
                .build() : null)
            .issuedBy(pass.getIssuedBy() != null ? ParkingPassDTO.UserDTO.builder()
                .id(pass.getIssuedBy().getId())
                .email(pass.getIssuedBy().getEmail())
                .build() : null)
            .validFrom(pass.getValidFrom())
            .validUntil(pass.getValidUntil())
            .zone(pass.getZone() != null ? ParkingPassDTO.ParkingZoneDTO.builder()
                .id(pass.getZone().getId())
                .name(pass.getZone().getName())
                .location(pass.getZone().getLocation())
                .hourlyRate(pass.getZone().getHourlyRate())
                .openTime(pass.getZone().getOpenTime())
                .closeTime(pass.getZone().getCloseTime())
                .build() : null)
            .space(pass.getSpace() != null ? ParkingPassDTO.ParkingSpaceDTO.builder()
                .id(pass.getSpace().getId())
                .number(pass.getSpace().getNumber())
                .status(pass.getSpace().getStatus() != null ? pass.getSpace().getStatus().name() : null)
                .build() : null)
            .isPermanent(pass.getIsPermanent())
            .build();
    }

    @Operation(summary = "Get ALL ParkingPasses (Admin only)", responses = {
            @ApiResponse(responseCode = "200", description = "All ParkingPasses retrieved"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ParkingPass>> getAllParkingPassesAdmin() {
        List<ParkingPass> allPasses = parkingPassService.getAllParkingPasses();
        return ResponseEntity.ok(allPasses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ParkingPass> getParkingPassById(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        User currentUser = userService.syncUserFromKeycloak(jwt);
        Optional<ParkingPass> passOpt = parkingPassService.getParkingPassById(id);

        if (passOpt.isEmpty()) return ResponseEntity.notFound().build();

        ParkingPass pass = passOpt.get();
        
        if (!pass.getIssuedBy().getId().equals(currentUser.getId())) {
            return ResponseEntity.status(403).build();
        }
        
        return ResponseEntity.ok(pass);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateParkingPass(
            @PathVariable Long id,
            @RequestBody ParkingPass parkingPass,
            @AuthenticationPrincipal Jwt jwt) {

        User currentUser = userService.syncUserFromKeycloak(jwt);
        Optional<ParkingPass> passOpt = parkingPassService.getParkingPassById(id);

        if (passOpt.isEmpty()) return ResponseEntity.notFound().build();

        ParkingPass existingPass = passOpt.get();
        
        if (!existingPass.getIssuedBy().getId().equals(currentUser.getId())) {
            return ResponseEntity.status(403).build();
        }
        
        try {
            ParkingPass updated = parkingPassService.updateParkingPass(id, parkingPass);
            return ResponseEntity.ok(updated);
        } catch (RuntimeException e) {
            if (e.getMessage().contains("Space is already reserved")) {
                return ResponseEntity.status(409).body(Map.of(
                    "error", "Space is already reserved for the new date",
                    "message", e.getMessage()
                ));
            }
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Failed to update reservation",
                "message", e.getMessage()
            ));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteParkingPass(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        try {
            User currentUser = userService.syncUserFromKeycloak(jwt);
            Optional<ParkingPass> passOpt = parkingPassService.getParkingPassById(id);
            
            if (passOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            
            ParkingPass pass = passOpt.get();
            
            if (!pass.getIssuedBy().getId().equals(currentUser.getId())) {
                return ResponseEntity.status(403).build();
            }
            
            System.out.println("=== DELETING RESERVATION DEBUG ===");
            System.out.println("Reservation ID: " + id);
            System.out.println("Space: " + (pass.getSpace() != null ? pass.getSpace().getId() : "null"));
            if (pass.getSpace() != null) {
                System.out.println("Current Space Status: " + pass.getSpace().getStatus());
            }
            System.out.println("================================");
            
            Long spaceId = null;
            Long zoneId = null;
            String licensePlate = null;
            String userId = null;
            
            if (pass.getSpace() != null) {
                spaceId = pass.getSpace().getId();
                System.out.println("🔄 Freeing space ID: " + spaceId + " from reservation " + id);
            }
            
            if (pass.getZone() != null) {
                zoneId = pass.getZone().getId();
            }
            
            if (pass.getVehicle() != null) {
                licensePlate = pass.getVehicle().getLicensePlate();
            }
            
            if (pass.getIssuedBy() != null) {
                userId = pass.getIssuedBy().getEmail();
            }
            
            parkingPassService.deleteParkingPass(id);
            System.out.println("✅ Reservation " + id + " deleted");
            
            if (zoneId != null && licensePlate != null) {
                gateLogService.logExitOpen(zoneId, licensePlate, userId);
                gateLogService.logExitClose(zoneId, licensePlate, userId);
            }
            
            if (spaceId != null) {
                try {
                    ParkingSpace updatedSpace = parkingSpaceService.updateParkingSpaceStatus(spaceId, ParkingStatus.FREE);
                    System.out.println("✅ Space " + spaceId + " status updated to: " + updatedSpace.getStatus());
                    
                    Optional<ParkingSpace> verifiedSpace = parkingSpaceService.getParkingSpaceById(spaceId);
                    if (verifiedSpace.isPresent()) {
                        System.out.println("✅ Verified Space " + spaceId + " status is: " + verifiedSpace.get().getStatus());
                    }
                } catch (Exception e) {
                    System.err.println("❌ Failed to update space status: " + e.getMessage());
                }
            }
            
            System.out.println("✅ ParkingPass " + id + " deleted by user " + currentUser.getId());
            
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            System.err.println("❌ Error in deleteParkingPass: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.notFound().build();
        }
    }

    @Operation(summary = "Delete unregistered ParkingPass by ID (no authentication required)", 
            responses = {
                @ApiResponse(responseCode = "204", description = "Unregistered ParkingPass deleted successfully"),
                @ApiResponse(responseCode = "404", description = "ParkingPass not found")
    })
    @DeleteMapping("/unregistered/{id}")
    @PermitAll
    public ResponseEntity<Void> deleteUnregisteredParkingPass(
            @PathVariable Long id,
            @RequestParam(required = false) String licensePlate) {
        try {
            Optional<ParkingPass> passOpt = parkingPassService.getParkingPassById(id);
            if (passOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            ParkingPass pass = passOpt.get();

            if (pass.getIssuedBy() != null) {
                return ResponseEntity.status(403).build();
            }

            Long spaceId = null;
            Long zoneId = null;
            
            if (pass.getSpace() != null) {
                spaceId = pass.getSpace().getId();
                System.out.println("🔄 Freeing space ID: " + spaceId + " from unregistered pass " + id);
            }
            
            if (pass.getZone() != null) {
                zoneId = pass.getZone().getId();
            }

            parkingPassService.deleteParkingPass(id);
            System.out.println("✅ Unregistered ParkingPass " + id + " deleted");
            
            if (zoneId != null && licensePlate != null) {
                gateLogService.logExitOpen(zoneId, licensePlate, null);
                gateLogService.logExitClose(zoneId, licensePlate, null);
            }

            if (spaceId != null) {
                try {
                    ParkingSpace updatedSpace = parkingSpaceService.updateParkingSpaceStatus(spaceId, ParkingStatus.FREE);
                    System.out.println("✅ Space " + spaceId + " status updated to: " + updatedSpace.getStatus());
                } catch (Exception e) {
                    System.err.println("❌ Failed to update space status: " + e.getMessage());
                }
            }

            return ResponseEntity.noContent().build();

        } catch (Exception e) {
            System.err.println("❌ Error deleting unregistered ParkingPass: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(500).build();
        }
    }

    @PostMapping("/vehicle/{vehicleId}/zone/{zoneId}/space/{spaceId}")
    public ResponseEntity<?> createParkingPassWithSpace(
            @PathVariable Long vehicleId,
            @PathVariable Long zoneId,
            @PathVariable Long spaceId,
            @RequestBody ParkingPass parkingPass) {

        Optional<Vehicle> vehicleOpt = vehicleService.getVehicleById(vehicleId);
        Optional<ParkingZone> zoneOpt = parkingZoneService.getParkingZoneById(zoneId);
        Optional<ParkingSpace> spaceOpt = parkingSpaceService.getParkingSpaceById(spaceId);

        if (vehicleOpt.isEmpty() || zoneOpt.isEmpty() || spaceOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        ParkingZone zone = zoneOpt.get();
        ParkingSpace space = spaceOpt.get();

        // ✅ NEW: First check — space is OCCUPIED now → IMMEDIATE 409
        if (space.getStatus() == ParkingStatus.OCCUPIED) {
            return ResponseEntity.status(409).body(Map.of(
                    "error", "Space is currently occupied",
                    "spaceId", spaceId
            ));
        }

        // Check if space already has a reservation for the selected date
        if (parkingPass.getValidFrom() != null) {
            LocalDate reservationDate = parkingPass.getValidFrom().toLocalDate();
            List<ParkingPass> existingReservations =
                    parkingPassService.findBySpaceIdAndReservationDate(spaceId, reservationDate);

            if (!existingReservations.isEmpty()) {
                return ResponseEntity.status(409).body(Map.of(
                        "error", "Space is already reserved for this date",
                        "date", reservationDate.toString(),
                        "spaceId", spaceId
                ));
            }
        }

        // Validate operating hours
        ResponseEntity<?> validationResponse = validateReservationTime(parkingPass.getValidFrom(), zone);
        if (validationResponse != null) {
            return validationResponse;
        }

        // Set validUntil if not provided
        if (parkingPass.getValidUntil() == null) {
            LocalDateTime validFrom = parkingPass.getValidFrom();
            LocalDate date = validFrom.toLocalDate();
            LocalTime closing = null;

            try {
                if (zone.getCloseTime() != null) {
                    closing = LocalTime.parse(zone.getCloseTime());
                }
            } catch (DateTimeParseException ignored) {}

            if (closing == null) {
                parkingPass.setValidUntil(date.atTime(23, 59, 59));
            } else {
                parkingPass.setValidUntil(LocalDateTime.of(date, closing));

                try {
                    LocalTime open = zone.getOpenTime() != null ? LocalTime.parse(zone.getOpenTime()) : null;
                    if (open != null && closing.isBefore(open)) {
                        parkingPass.setValidUntil(LocalDateTime.of(date.plusDays(1), closing));
                    }
                } catch (Exception ignored) {}
            }
        }

        // Reservation date rules for today/future
        LocalDate today = LocalDate.now();
        LocalDate reservationDate = parkingPass.getValidFrom().toLocalDate();

        if (reservationDate.equals(today) && parkingPass.getValidFrom().isAfter(LocalDateTime.now())) {
            space.setStatus(ParkingStatus.RESERVED);
            parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.RESERVED);
            log.info("Space {} set to RESERVED for today's future reservation", space.getNumber());
        } else if (reservationDate.isAfter(today)) {
            log.info("Space {} remains FREE for future date {}", space.getNumber(), reservationDate);
        }

        parkingPass.setVehicle(vehicleOpt.get());
        parkingPass.setZone(zone);
        parkingPass.setSpace(space);
        parkingPass.setIssuedBy(vehicleOpt.get().getOwner());
        parkingPass.setIsPermanent(false);
        parkingPass.setReservationDate(reservationDate);

        try {
            ParkingPass created = parkingPassService.createParkingPass(parkingPass);

            return ResponseEntity.ok(created);
        } catch (RuntimeException e) {

            // Revert status if we had changed it
            if (reservationDate.equals(today)) {
                parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.FREE);
            }

            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Failed to create reservation",
                    "message", e.getMessage()
            ));
        }
    }
    // Add this to ParkingPassController.java - replaces the existing unregistered endpoint

    @Operation(summary = "Create unregistered parking pass with random FREE space", responses = {
        @ApiResponse(responseCode = "200", description = "ParkingPass created with random space"),
        @ApiResponse(responseCode = "404", description = "Zone not found or no free spaces available"),
        @ApiResponse(responseCode = "400", description = "Invalid request")
    })
    @PostMapping("/unregistered/zone/{zoneId}")
    @PermitAll
    public ResponseEntity<?> createUnregisteredParkingPass(
            @PathVariable Long zoneId,
            @RequestBody UnregisteredParkingRequest request) {

        System.out.println("=== UNREGISTERED PARKING PASS CREATION ===");
        System.out.println("Zone ID: " + zoneId);
        System.out.println("License Plate: " + request.getLicensePlate());
        System.out.println("==========================================");

        try {
            // 1. Verify zone
            Optional<ParkingZone> zoneOpt = parkingZoneService.getParkingZoneById(zoneId);
            if (zoneOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            ParkingZone zone = zoneOpt.get();

            // Validate current time against parking zone hours
            ResponseEntity<?> validationResponse = validateCurrentTime(zone);
            if (validationResponse != null) {
                return validationResponse;
            }

            // 2. Find FREE spaces
            List<ParkingSpace> freeSpaces = zone.getSpaces().stream()
                    .filter(space -> space.getStatus() == ParkingStatus.FREE)
                    .collect(Collectors.toList());

            if (freeSpaces.isEmpty()) {
                System.err.println("❌ No free spaces available in zone " + zoneId);
                return ResponseEntity.status(409).body("No free parking spaces available");
            }

            // 3. Choose random space
            Random random = new Random();
            ParkingSpace selectedSpace = freeSpaces.get(random.nextInt(freeSpaces.size()));
            
            System.out.println("✅ Selected random space: " + selectedSpace.getNumber() + " (ID: " + selectedSpace.getId() + ")");

            // 4. CRITICAL FIX: Set space to OCCUPIED immediately for unregistered users
            // Unregistered users start parking immediately, not in the future
            selectedSpace.setStatus(ParkingStatus.OCCUPIED);
            parkingSpaceService.updateParkingSpaceStatus(selectedSpace.getId(), ParkingStatus.OCCUPIED);

            // 5. Create ParkingPass without Vehicle and User (unregistered)
            LocalDateTime now = LocalDateTime.now(ZoneId.of("Europe/Lisbon"));
            LocalDate today = now.toLocalDate();
            
            ParkingPass parkingPass = new ParkingPass();
            parkingPass.setZone(zone);
            parkingPass.setSpace(selectedSpace);
            parkingPass.setValidFrom(now); // Starts NOW
            parkingPass.setValidUntil(today.atTime(23, 59, 59)); // Ends at midnight
            parkingPass.setIssuedBy(null); // No user
            parkingPass.setVehicle(null);  // No vehicle
            parkingPass.setIsPermanent(false);
            parkingPass.setReservationDate(today); // Today's date

            ParkingPass created = parkingPassService.createParkingPass(parkingPass);

            System.out.println("✅ Unregistered ParkingPass created: ID " + created.getId());
            System.out.println("   Space: " + selectedSpace.getNumber());
            System.out.println("   Status: OCCUPIED (immediate use)");
            System.out.println("   Date: " + created.getReservationDate());
            System.out.println("==========================================");
            
            // 🚪 Log gate opening/closing for entry
            gateLogService.logEntryOpen(zoneId, request.getLicensePlate(), null);
            gateLogService.logEntryClose(zoneId, request.getLicensePlate(), null);

            // 6. Return response
            UnregisteredParkingResponse response = new UnregisteredParkingResponse();
            response.setPassId(created.getId());
            response.setSpaceNumber(selectedSpace.getNumber());
            response.setSpaceId(selectedSpace.getId());
            response.setLicensePlate(request.getLicensePlate());
            response.setZoneId(zoneId);
            response.setZoneName(zone.getName());
            response.setEntryTime(created.getValidFrom());

            return ResponseEntity.ok(response);

        } catch (DataIntegrityViolationException e) {
            System.err.println("❌ Database constraint violation: " + e.getMessage());
            return ResponseEntity.status(500).body(Map.of(
                "error", "Database constraint error",
                "message", "Vehicle ID cannot be null. Please check database schema."
            ));
        } catch (Exception e) {
            System.err.println("❌ Error creating unregistered parking pass: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of(
                "error", "Internal server error",
                "message", e.getMessage()
            ));
        }
    }
    @GetMapping("/zone/{zoneId}")
    public ResponseEntity<List<ParkingPass>> getParkingPassesByZone(@PathVariable Long zoneId) {
        List<ParkingPass> passes = parkingPassService.getParkingPassesByZoneId(zoneId);
        return ResponseEntity.ok(passes);
    }

    // ================= Date-based Reservation Endpoints =================

    @Operation(summary = "Check space availability for a specific date", responses = {
        @ApiResponse(responseCode = "200", description = "Availability information retrieved"),
        @ApiResponse(responseCode = "404", description = "Space not found")
    })
    @GetMapping("/space/{spaceId}/availability/{date}")
    public ResponseEntity<?> checkSpaceAvailability(
            @PathVariable Long spaceId,
            @PathVariable String date) {
        
        try {
            LocalDate reservationDate = LocalDate.parse(date);
            Optional<ParkingSpace> spaceOpt = parkingSpaceService.getParkingSpaceById(spaceId);
            
            if (spaceOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            
            // Get all reservations for this space
            List<ParkingPass> allReservations = parkingPassService.findBySpaceId(spaceId);
            
            // Check if space is available for the requested date
            boolean isAvailable = allReservations.stream()
                .noneMatch(res -> {
                    // Permanent reservations always block the space
                    if (res.getIsPermanent()) {
                        return true;
                    }
                    
                    // Check if the reservation is for the requested date
                    return reservationDate.equals(res.getReservationDate());
                });
            
            return ResponseEntity.ok(Map.of(
                "spaceId", spaceId,
                "spaceNumber", spaceOpt.get().getNumber(),
                "date", reservationDate.toString(),
                "available", isAvailable,
                "existingReservations", allReservations.size()
            ));
            
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Invalid date format",
                "message", "Date should be in YYYY-MM-DD format"
            ));
        }
    }

    @Operation(summary = "Get space availability for a date range", responses = {
        @ApiResponse(responseCode = "200", description = "Availability information retrieved"),
        @ApiResponse(responseCode = "404", description = "Space not found"),
        @ApiResponse(responseCode = "400", description = "Invalid date range")
    })
    @GetMapping("/space/{spaceId}/availability")
    public ResponseEntity<?> getSpaceAvailabilityForRange(
            @PathVariable Long spaceId,
            @RequestParam String startDate,
            @RequestParam String endDate) {
        
        try {
            LocalDate start = LocalDate.parse(startDate);
            LocalDate end = LocalDate.parse(endDate);
            
            if (start.isAfter(end)) {
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "Invalid date range",
                    "message", "Start date must be before or equal to end date"
                ));
            }
            
            Optional<ParkingSpace> spaceOpt = parkingSpaceService.getParkingSpaceById(spaceId);
            
            if (spaceOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            
            List<ParkingPass> reservations = parkingPassService.findBySpaceIdAndReservationDateBetween(spaceId, start, end);
            
            // Create availability map for each day in range
            Map<String, Boolean> availabilityMap = new java.util.HashMap<>();
            LocalDate currentDate = start;
            
            while (!currentDate.isAfter(end)) {
                final LocalDate date = currentDate;
                boolean isAvailable = reservations.stream()
                    .noneMatch(r -> r.getReservationDate() != null && r.getReservationDate().equals(date));
                availabilityMap.put(date.toString(), isAvailable);
                currentDate = currentDate.plusDays(1);
            }
            
            return ResponseEntity.ok(Map.of(
                "spaceId", spaceId,
                "spaceNumber", spaceOpt.get().getNumber(),
                "startDate", start.toString(),
                "endDate", end.toString(),
                "availability", availabilityMap,
                "totalDays", availabilityMap.size()
            ));
            
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Invalid date format",
                "message", "Dates should be in YYYY-MM-DD format"
            ));
        }
    }

    @Operation(summary = "Find available spaces for a specific zone and date", responses = {
    @ApiResponse(responseCode = "200", description = "Available spaces retrieved"),
    @ApiResponse(responseCode = "404", description = "Zone not found")
})
@GetMapping("/zone/{zoneId}/availability/{date}")
public ResponseEntity<?> findAvailableSpacesForZoneAndDate(
        @PathVariable Long zoneId,
        @PathVariable String date) {
    
    try {
        LocalDate reservationDate = LocalDate.parse(date);
        LocalDate today = LocalDate.now();
        boolean isToday = reservationDate.equals(today);
        
        Optional<ParkingZone> zoneOpt = parkingZoneService.getParkingZoneById(zoneId);
        
        if (zoneOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        ParkingZone zone = zoneOpt.get();
        List<ParkingSpace> allSpaces = zone.getSpaces();
        
        System.out.println("=== AVAILABILITY CHECK ===");
        System.out.println("Zone: " + zone.getName());
        System.out.println("Requested Date: " + reservationDate);
        System.out.println("Today: " + today);
        System.out.println("Is today: " + isToday);
        System.out.println("Total spaces: " + allSpaces.size());
        
        // Get reservations for this zone on the SPECIFIC date
        List<ParkingPass> dateReservations = parkingPassRepository.findByZoneIdAndReservationDate(zoneId, reservationDate);
        System.out.println("Reservations for " + reservationDate + ": " + dateReservations.size());
        
        // Get permanent reservations for this zone
        List<ParkingPass> permanentReservations = parkingPassRepository.findPermanentReservationsByZoneId(zoneId);
        System.out.println("Permanent reservations: " + permanentReservations.size());
        
        // Create list of available spaces
        List<Map<String, Object>> availableSpaces = new ArrayList<>();
        
        for (ParkingSpace space : allSpaces) {
            boolean isAvailable = true;
            String reason = "";
            
            // Check 1: Permanent reservations (always block the space)
            boolean hasPermanentReservation = permanentReservations.stream()
                .anyMatch(res -> res.getSpace() != null && res.getSpace().getId().equals(space.getId()));
            
            if (hasPermanentReservation) {
                isAvailable = false;
                reason = "permanent reservation";
            }
            
            // Check 2: Reservations for the specific date
            if (isAvailable) {
                boolean hasReservationForDate = dateReservations.stream()
                    .anyMatch(res -> res.getSpace() != null && res.getSpace().getId().equals(space.getId()));
                
                if (hasReservationForDate) {
                    isAvailable = false;
                    reason = "reserved for " + reservationDate;
                }
            }
            
            // Check 3: For TODAY only, also check current space status
            if (isAvailable && isToday) {
                // For today, we need to check the CURRENT status of the space
                if (space.getStatus() == ParkingStatus.OCCUPIED || space.getStatus() == ParkingStatus.RESERVED) {
                    isAvailable = false;
                    reason = "currently " + space.getStatus().name().toLowerCase();
                }
            }
            
            if (isAvailable) {
                Map<String, Object> spaceInfo = new HashMap<>();
                spaceInfo.put("id", space.getId());
                spaceInfo.put("number", space.getNumber());
                spaceInfo.put("available", true);
                // Add current status for today
                if (isToday) {
                    spaceInfo.put("currentStatus", space.getStatus().name());
                }
                availableSpaces.add(spaceInfo);
            } else {
                System.out.println("Space " + space.getNumber() + " not available: " + reason);
            }
        }
        
        System.out.println("Available spaces for " + reservationDate + ": " + availableSpaces.size() + "/" + allSpaces.size());
        System.out.println("========================");
        
        return ResponseEntity.ok(Map.of(
            "zoneId", zoneId,
            "zoneName", zone.getName(),
            "date", reservationDate.toString(),
            "totalSpaces", allSpaces.size(),
            "availableSpaces", availableSpaces.size(),
            "availableSpacesList", availableSpaces
        ));
        
    } catch (Exception e) {
        System.err.println("Error in availability check: " + e.getMessage());
        e.printStackTrace();
        return ResponseEntity.badRequest().body(Map.of(
            "error", "Invalid date format",
            "message", "Date should be in YYYY-MM-DD format"
        ));
    }
}
    // ================= Validation Methods =================

    private ResponseEntity<?> validateReservationTime(LocalDateTime reservationTime, ParkingZone zone) {
        if (reservationTime == null) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Reservation time is required"
            ));
        }
    
        // Check if reservation is in the past
        if (reservationTime.isBefore(LocalDateTime.now())) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Cannot make reservation in the past"
            ));
        }
    
        // Check if reservation is too far in the future (max 30 days)
        if (reservationTime.isAfter(LocalDateTime.now().plusDays(30))) {
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Reservations can only be made up to 30 days in advance"
            ));
        }
    
        // Check if parking zone has operating hours and validate against them
        if (zone.getOpenTime() != null && zone.getCloseTime() != null) {
            try {
                LocalTime reservationLocalTime = reservationTime.toLocalTime();
                LocalTime openTime = LocalTime.parse(zone.getOpenTime());
                LocalTime closeTime = LocalTime.parse(zone.getCloseTime());
    
                // Handle overnight parking (e.g., 20:00 - 08:00)
                if (closeTime.isBefore(openTime)) {
                    // Overnight scenario - reservation time should be after openTime OR before closeTime
                    if (!(reservationLocalTime.isAfter(openTime) || reservationLocalTime.isBefore(closeTime))) {
                        return ResponseEntity.badRequest().body(Map.of(
                            "error", "Reservation time is outside parking operating hours",
                            "operating_hours", zone.getOpenTime() + " - " + zone.getCloseTime()
                        ));
                    }
                } else {
                    // Normal daytime scenario
                    if (reservationLocalTime.isBefore(openTime) || reservationLocalTime.isAfter(closeTime)) {
                        return ResponseEntity.badRequest().body(Map.of(
                            "error", "Reservation time is outside parking operating hours",
                            "operating_hours", zone.getOpenTime() + " - " + zone.getCloseTime()
                        ));
                    }
                }
            } catch (DateTimeParseException e) {
                log.warn("Invalid time format in parking zone {}: openTime={}, closeTime={}", 
                    zone.getId(), zone.getOpenTime(), zone.getCloseTime());
            }
        }
    
        return null; // Validation passed
    }

    private ResponseEntity<?> validateCurrentTime(ParkingZone zone) {
        // Check if parking zone is currently open
        if (zone.getOpenTime() != null && zone.getCloseTime() != null) {
            try {
                LocalTime currentTime = LocalTime.now();
                LocalTime openTime = LocalTime.parse(zone.getOpenTime());
                LocalTime closeTime = LocalTime.parse(zone.getCloseTime());

                boolean isOpen;
                if (closeTime.isBefore(openTime)) {
                    // Overnight scenario - current time should be after openTime OR before closeTime
                    isOpen = currentTime.isAfter(openTime) || currentTime.isBefore(closeTime);
                } else {
                    // Normal daytime scenario
                    isOpen = !currentTime.isBefore(openTime) && !currentTime.isAfter(closeTime);
                }

                if (!isOpen) {
                    return ResponseEntity.badRequest().body(Map.of(
                        "error", "Parking zone is currently closed",
                        "operating_hours", zone.getOpenTime() + " - " + zone.getCloseTime()
                    ));
                }
            } catch (DateTimeParseException e) {
                log.warn("Invalid time format in parking zone {}: openTime={}, closeTime={}", 
                    zone.getId(), zone.getOpenTime(), zone.getCloseTime());
            }
        }

        return null; // Validation passed
    }

    // ✅ DTOs para unregistered
    public static class UnregisteredParkingRequest {
        private String licensePlate;

        public String getLicensePlate() {
            return licensePlate;
        }

        public void setLicensePlate(String licensePlate) {
            this.licensePlate = licensePlate;
        }
    }

    public static class UnregisteredParkingResponse {
        private Long passId;
        private String spaceNumber;
        private Long spaceId;
        private String licensePlate;
        private Long zoneId;
        private String zoneName;
        private LocalDateTime entryTime;

        // Getters and Setters
        public Long getPassId() { return passId; }
        public void setPassId(Long passId) { this.passId = passId; }
        
        public String getSpaceNumber() { return spaceNumber; }
        public void setSpaceNumber(String spaceNumber) { this.spaceNumber = spaceNumber; }
        
        public Long getSpaceId() { return spaceId; }
        public void setSpaceId(Long spaceId) { this.spaceId = spaceId; }
        
        public String getLicensePlate() { return licensePlate; }
        public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }
        
        public Long getZoneId() { return zoneId; }
        public void setZoneId(Long zoneId) { this.zoneId = zoneId; }
        
        public String getZoneName() { return zoneName; }
        public void setZoneName(String zoneName) { this.zoneName = zoneName; }
        
        public LocalDateTime getEntryTime() { return entryTime; }
        public void setEntryTime(LocalDateTime entryTime) { this.entryTime = entryTime; }
    }
}