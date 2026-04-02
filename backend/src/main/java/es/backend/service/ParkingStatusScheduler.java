package es.backend.service;

import es.backend.entity.ParkingPass;
import es.backend.entity.ParkingSpace;
import es.backend.enums.ParkingStatus;
import es.backend.repositories.ParkingPassRepository;
import es.backend.service.ParkingSpaceService;
import es.backend.service.ParkingZoneService;
import es.backend.service.GateLogService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ParkingStatusScheduler {

    private final ParkingPassRepository parkingPassRepository;
    private final ParkingSpaceService parkingSpaceService;
    private final GateLogService gateLogService;
    private final ParkingZoneService parkingZoneService;
    
    private final Set<Long> processedReservationIds = new HashSet<>();

    public ParkingStatusScheduler(
            ParkingPassRepository parkingPassRepository,
            ParkingSpaceService parkingSpaceService,
            GateLogService gateLogService,
            ParkingZoneService parkingZoneService) {
        this.parkingPassRepository = parkingPassRepository;
        this.parkingSpaceService = parkingSpaceService;
        this.gateLogService = gateLogService;
        this.parkingZoneService = parkingZoneService;
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void updateParkingSpaceStatuses() {
        ZoneId lisbonZone = ZoneId.of("Europe/Lisbon");
        LocalDateTime now = LocalDateTime.now(lisbonZone);
        LocalDate today = now.toLocalDate();

        System.out.println("\n[SCHEDULER] ========= RUNNING AT: " + now + " =========");
        System.out.println("[SCHEDULER] Today's date: " + today);

        processedReservationIds.clear();

        List<ParkingPass> todaysReservations = parkingPassRepository.findByReservationDate(today);
        
        System.out.println("[SCHEDULER] Found " + todaysReservations.size() + " reservations for today (reservationDate = " + today + ")");
        
        for (ParkingPass pass : todaysReservations) {
            processTodayReservation(pass, now, today);
        }
        
        List<ParkingPass> activePasses = parkingPassRepository.findCurrentlyActiveReservations(now);
        System.out.println("[SCHEDULER] Found " + activePasses.size() + " currently active reservations");
        
        for (ParkingPass pass : activePasses) {
            if (processedReservationIds.contains(pass.getId())) {
                continue;
            }
            
            if (isReservationSpanningToday(pass, today)) {
                System.out.println("[SCHEDULER] Processing overnight reservation ID: " + pass.getId());
                processTodayReservation(pass, now, today);
            }
        }
        
        ensurePermanentReservationsStatus();
        
        cleanupExpiredReservations(now, today);
        
        System.out.println("[SCHEDULER] ========= COMPLETED =========\n");
    }

    @Scheduled(cron = "0 0 0 * * ?")
    @Transactional
    public void handleDailyReservationTransitions() {
        ZoneId lisbonZone = ZoneId.of("Europe/Lisbon");
        LocalDate today = LocalDate.now(lisbonZone);
        LocalDateTime now = LocalDateTime.now(lisbonZone);
        
        System.out.println("\n[DAILY SCHEDULER] ========= PROCESSING FOR: " + today + " =========");

       
        cleanupExpiredReservations(now, today);

        initializeTodaysReservations(today, now);
        
        ensurePermanentReservationsStatus();
        
        System.out.println("[DAILY SCHEDULER] ========= COMPLETED =========\n");
    }

    private void processTodayReservation(ParkingPass pass, LocalDateTime now, LocalDate today) {
        if (pass.getSpace() == null || processedReservationIds.contains(pass.getId())) {
            return;
        }

        processedReservationIds.add(pass.getId());

        ParkingSpace space = pass.getSpace();
        
        System.out.println("[SCHEDULER] Processing pass ID: " + pass.getId() + 
                         " | Space: " + space.getNumber() + 
                         " | Current Status: " + space.getStatus() +
                         " | ValidFrom: " + pass.getValidFrom() +
                         " | ValidUntil: " + pass.getValidUntil() +
                         " | ReservationDate: " + pass.getReservationDate());

     
        if (isReservationActive(pass, now)) {
           
            if (space.getStatus() != ParkingStatus.OCCUPIED) {
                space.setStatus(ParkingStatus.OCCUPIED);
                parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.OCCUPIED);
                
            
                logGateEntry(pass);
                
                System.out.println("[SCHEDULER] ✅ Space " + space.getNumber() + " set to OCCUPIED (reservation active)");
            } else {
                System.out.println("[SCHEDULER] Space " + space.getNumber() + " already OCCUPIED");
            }
        } else if (isReservationFuture(pass, now)) {
           
            if (pass.getReservationDate() != null && pass.getReservationDate().equals(today)) {
                if (space.getStatus() != ParkingStatus.RESERVED) {
                    space.setStatus(ParkingStatus.RESERVED);
                    parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.RESERVED);
                    
                    System.out.println("[SCHEDULER] ✅ Space " + space.getNumber() + " set to RESERVED for today's future reservation");
                } else {
                    System.out.println("[SCHEDULER] Space " + space.getNumber() + " already RESERVED");
                }
            } else {
                System.out.println("[SCHEDULER] ⚠️ Skipping RESERVED status - reservation is for future date: " + 
                                 pass.getReservationDate());
            }
        } else if (isReservationExpired(pass, now)) {
            if (space.getStatus() != ParkingStatus.FREE) {
                space.setStatus(ParkingStatus.FREE);
                parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.FREE);
                
                logGateExit(pass);
                
                System.out.println("[SCHEDULER] ✅ Space " + space.getNumber() + " freed after expiration");
                
                parkingPassRepository.delete(pass);
                System.out.println("[SCHEDULER] ✅ Deleted expired reservation ID: " + pass.getId());
            } else {
                System.out.println("[SCHEDULER] Space " + space.getNumber() + " already FREE");
            }
        }
    }

    private void cleanupExpiredReservations(LocalDateTime now, LocalDate today) {
        List<ParkingPass> allNonPermanent = parkingPassRepository.findAllNonPermanent();
        
        int expiredCount = 0;
        for (ParkingPass reservation : allNonPermanent) {
            if (reservation.getSpace() != null && isReservationExpired(reservation, now)) {
                ParkingSpace space = reservation.getSpace();
                
                if (space.getStatus() != ParkingStatus.FREE) {
                    space.setStatus(ParkingStatus.FREE);
                    parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.FREE);
                    
                    System.out.println("[CLEANUP] ✅ Freed space " + space.getNumber() + 
                                     " from expired reservation (ID: " + reservation.getId() + 
                                     ") valid until: " + reservation.getValidUntil());
                    
                    logGateExit(reservation);
                }
                
                parkingPassRepository.delete(reservation);
                expiredCount++;
                System.out.println("[CLEANUP] ✅ Deleted expired reservation ID: " + reservation.getId());
            }
        }
        
        if (expiredCount > 0) {
            System.out.println("[CLEANUP] Removed " + expiredCount + " expired reservations");
        }
    }

    private void initializeTodaysReservations(LocalDate today, LocalDateTime now) {
        List<ParkingPass> todaysReservations = parkingPassRepository.findByReservationDate(today);
        
        System.out.println("[DAILY] Initializing " + todaysReservations.size() + " reservations for " + today);
        
        for (ParkingPass reservation : todaysReservations) {
            if (reservation.getSpace() == null || reservation.getIsPermanent()) {
                continue;
            }
            
            ParkingSpace space = reservation.getSpace();
            
            if (isReservationActive(reservation, now)) {
                if (space.getStatus() != ParkingStatus.OCCUPIED) {
                    space.setStatus(ParkingStatus.OCCUPIED);
                    parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.OCCUPIED);
                    
                    logGateEntry(reservation);
                    
                    System.out.println("[DAILY] ✅ Space " + space.getNumber() + 
                                     " set to OCCUPIED for active reservation (ID: " + 
                                     reservation.getId() + ")");
                }
            } else if (isReservationFuture(reservation, now)) {
                if (space.getStatus() != ParkingStatus.RESERVED) {
                    space.setStatus(ParkingStatus.RESERVED);
                    parkingSpaceService.updateParkingSpaceStatus(space.getId(), ParkingStatus.RESERVED);
                    
                    System.out.println("[DAILY] ✅ Space " + space.getNumber() + 
                                     " set to RESERVED for today's future reservation (ID: " + 
                                     reservation.getId() + ")");
                }
            }
        }
    }

    private void ensurePermanentReservationsStatus() {
        List<ParkingPass> permanentReservations = parkingPassRepository.findByIsPermanent(true);
        
        if (!permanentReservations.isEmpty()) {
            System.out.println("[PERMANENT] Checking " + permanentReservations.size() + " permanent reservations");
            
            for (ParkingPass permanentRes : permanentReservations) {
                if (permanentRes.getSpace() != null && permanentRes.getSpace().getStatus() != ParkingStatus.RESERVED) {
                    permanentRes.getSpace().setStatus(ParkingStatus.RESERVED);
                    parkingSpaceService.updateParkingSpaceStatus(permanentRes.getSpace().getId(), ParkingStatus.RESERVED);
                    System.out.println("[PERMANENT] ✅ Permanent space " + permanentRes.getSpace().getNumber() + " set to RESERVED");
                }
            }
        }
    }

    private boolean isReservationActive(ParkingPass pass, LocalDateTime now) {
        return pass.getValidFrom() != null && 
               pass.getValidUntil() != null &&
               !now.isBefore(pass.getValidFrom()) && 
               now.isBefore(pass.getValidUntil());
    }

    private boolean isReservationFuture(ParkingPass pass, LocalDateTime now) {
        return pass.getValidFrom() != null && now.isBefore(pass.getValidFrom());
    }

    private boolean isReservationExpired(ParkingPass pass, LocalDateTime now) {
        return pass.getValidUntil() != null && now.isAfter(pass.getValidUntil());
    }
    
    private boolean isReservationSpanningToday(ParkingPass pass, LocalDate today) {
        if (pass.getValidFrom() == null || pass.getValidUntil() == null) {
            return false;
        }
        
        LocalDate validFromDate = pass.getValidFrom().toLocalDate();
        LocalDate validUntilDate = pass.getValidUntil().toLocalDate();
        
       
        return (validFromDate.isBefore(today) && validUntilDate.equals(today)) ||
               (validFromDate.equals(today) && validUntilDate.isAfter(today)) ||
               (validFromDate.isBefore(today) && validUntilDate.isAfter(today));
    }

    private void logGateEntry(ParkingPass pass) {
        if (pass.getVehicle() != null && pass.getZone() != null) {
            String licensePlate = pass.getVehicle().getLicensePlate();
            String userId = pass.getIssuedBy() != null ? pass.getIssuedBy().getEmail() : null;
            
            gateLogService.logEntryOpen(pass.getZone().getId(), licensePlate, userId);
            gateLogService.logEntryClose(pass.getZone().getId(), licensePlate, userId);
            
            System.out.println("[SCHEDULER] ✅ Logged entry for vehicle: " + licensePlate + " on pass ID: " + pass.getId());
        } else {
            System.out.println("[SCHEDULER] ⚠️ Cannot log entry: vehicle or zone is null for pass ID: " + pass.getId());
        }
    }

    private void logGateExit(ParkingPass pass) {
        if (pass.getVehicle() != null && pass.getZone() != null) {
            String licensePlate = pass.getVehicle().getLicensePlate();
            String userId = pass.getIssuedBy() != null ? pass.getIssuedBy().getEmail() : null;
            
            gateLogService.logExitOpen(pass.getZone().getId(), licensePlate, userId);
            gateLogService.logExitClose(pass.getZone().getId(), licensePlate, userId);
            
            System.out.println("[SCHEDULER] ✅ Logged exit for vehicle: " + licensePlate + " on pass ID: " + pass.getId());
        } else {
            System.out.println("[SCHEDULER] ⚠️ Cannot log exit: vehicle or zone is null for pass ID: " + pass.getId());
        }
    }
}