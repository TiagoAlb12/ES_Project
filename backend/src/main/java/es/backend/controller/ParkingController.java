package es.backend.controller;

import es.backend.dto.*;
import es.backend.entity.ParkingEntry;
import es.backend.entity.ParkingPass;
import es.backend.entity.ParkingZone;
import es.backend.enums.ParkingStatus;
import es.backend.service.ParkingService;
import es.backend.service.ParkingPassService;
import es.backend.service.ParkingZoneService;
import es.backend.service.PaymentGatewayService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/parking")
@Slf4j
public class ParkingController {

    private final ParkingService parkingService;
    private final PaymentGatewayService paymentGatewayService;
    private final ParkingZoneService parkingZoneService;
    private final ParkingPassService parkingPassService;

    public ParkingController(ParkingService parkingService, 
                            PaymentGatewayService paymentGatewayService,
                            ParkingZoneService parkingZoneService,
                            ParkingPassService parkingPassService) {
        this.parkingService = parkingService;
        this.paymentGatewayService = paymentGatewayService;
        this.parkingZoneService = parkingZoneService;
        this.parkingPassService = parkingPassService;
    }

    @PostMapping("/entry")
    public ResponseEntity<?> createParkingEntry(@RequestBody PaymentAuthorizationRequest request) {
        log.info("Creating parking entry for: {}", request.getLicensePlate());
        
        try {
            PaymentAuthorizationResponse authResponse = paymentGatewayService.authorizePayment(request);
            
            ParkingEntry entry = parkingService.createEntry(request, authResponse);
            
            Map<String, Object> response = new HashMap<>();
            response.put("id", entry.getId());
            response.put("licensePlate", entry.getLicensePlate());
            response.put("entryTime", entry.getEntryTime());
            response.put("authorizationCode", entry.getAuthorizationCode());
            response.put("transactionId", entry.getTransactionId());
            response.put("holdAmount", entry.getHoldAmount());
            response.put("status", entry.getStatus());
            response.put("cardLast4", entry.getCardLast4());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error creating parking entry", e);
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }

    @PostMapping("/exit")
    public ResponseEntity<?> processExit(@RequestBody Map<String, Object> request) {
        String licensePlate = (String) request.get("licensePlate");
        Long parkingZoneId = Long.parseLong(request.get("parkingZoneId").toString());
        
        log.info("Processing exit for: {}", licensePlate);
        
        try {
            ParkingEntry entry = parkingService.processExit(licensePlate, parkingZoneId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("id", entry.getId());
            response.put("licensePlate", entry.getLicensePlate());
            response.put("entryTime", entry.getEntryTime());
            response.put("exitTime", entry.getExitTime());
            response.put("duration", calculateDurationString(entry));
            response.put("amount", entry.getFinalAmount());
            response.put("status", entry.getStatus());
            response.put("transactionId", entry.getCaptureTransactionId());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error processing exit", e);
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }

    @GetMapping("/active/{licensePlate}")
    public ResponseEntity<?> getActiveEntry(@PathVariable String licensePlate) {
        try {
            ParkingEntry entry = parkingService.getActiveEntry(licensePlate);
            
            Map<String, Object> response = new HashMap<>();
            response.put("id", entry.getId());
            response.put("licensePlate", entry.getLicensePlate());
            response.put("entryTime", entry.getEntryTime());
            response.put("parkingZoneId", entry.getParkingZoneId());
            response.put("status", entry.getStatus());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }
    
    @PostMapping("/lookup")
    public ResponseEntity<?> lookupActiveParking(@RequestBody Map<String, String> request) {
        String licensePlate = request.get("licensePlate");
        String cardLast4 = request.get("cardLast4");

        String normalizedPlate = licensePlate.replaceAll("-", "").toUpperCase();

        log.info("Looking up parking for plate: {} (normalized: {}) with card: ****{}", licensePlate, normalizedPlate, cardLast4);

        try {
            ParkingEntry entry = parkingService.getActiveEntryByPlateAndCard(normalizedPlate, cardLast4);

            Map<String, Object> response = new HashMap<>();
            response.put("id", entry.getId());
            response.put("licensePlate", entry.getLicensePlate());
            response.put("parkingZoneId", entry.getParkingZoneId());
            response.put("entryTime", entry.getEntryTime());
            response.put("holdAmount", entry.getHoldAmount());
            response.put("transactionId", entry.getTransactionId());
            response.put("authorizationCode", entry.getAuthorizationCode());
            response.put("cardLast4", entry.getCardLast4());
            response.put("status", entry.getStatus());

            try {
                Optional<ParkingZone> zoneOpt = parkingZoneService.getParkingZoneById(entry.getParkingZoneId());
                if (zoneOpt.isPresent()) {
                    List<ParkingPass> activePasses = parkingPassService.getParkingPassesByZoneId(entry.getParkingZoneId());
                    
                    Optional<ParkingPass> matchingPass = activePasses.stream()
                        .filter(pass -> pass.getSpace() != null 
                                && pass.getSpace().getStatus() == ParkingStatus.OCCUPIED
                                && pass.getValidFrom() != null
                                && Math.abs(java.time.Duration.between(pass.getValidFrom(), entry.getEntryTime()).toMinutes()) < 5)
                        .findFirst();
                    
                    if (matchingPass.isPresent()) {
                        ParkingPass pass = matchingPass.get();
                        response.put("passId", pass.getId());
                        response.put("spaceId", pass.getSpace().getId());
                        response.put("spaceNumber", pass.getSpace().getNumber());
                        log.info("✅ Found matching ParkingPass: passId={}, spaceId={}, spaceNumber={}", 
                            pass.getId(), pass.getSpace().getId(), pass.getSpace().getNumber());
                    } else {
                        log.warn("⚠️ No matching ParkingPass found for entry {}", entry.getId());
                    }
                }
            } catch (Exception e) {
                log.warn("⚠️ Could not retrieve ParkingPass info: {}", e.getMessage());
            }

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Parking lookup failed", e);
            Map<String, String> error = new HashMap<>();
            error.put("error", "No active parking found or invalid credentials");
            return ResponseEntity.status(404).body(error);
        }
    }

    
    private String calculateDurationString(ParkingEntry entry) {
        Duration duration = Duration.between(entry.getEntryTime(), entry.getExitTime());
        long hours = duration.toHours();
        long minutes = duration.toMinutes() % 60;
        return String.format("%dh %dmin", hours, minutes);
    }
}