package es.backend.service.impl;

import es.backend.entity.ParkingPass;
import es.backend.enums.ParkingStatus;
import es.backend.repositories.ParkingPassRepository;
import es.backend.service.ParkingPassService;
import es.backend.service.ParkingSpaceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ParkingPassImpl implements ParkingPassService {

    @Autowired
    private ParkingPassRepository parkingPassRepository;
    
    @Autowired
    private ParkingSpaceService parkingSpaceService;

    @Override
    @Transactional
    public ParkingPass createParkingPass(ParkingPass parkingPass) {
        if (parkingPass.getValidFrom() != null) {
            parkingPass.setReservationDate(parkingPass.getValidFrom().toLocalDate());
        }
        
        if (parkingPass.getSpace() != null && parkingPass.getReservationDate() != null && !parkingPass.getIsPermanent()) {
            boolean hasConflict = hasReservationConflict(
                parkingPass.getSpace().getId(),
                parkingPass.getValidFrom(),
                parkingPass.getValidUntil(),
                parkingPass.getReservationDate()
            );
            
            if (hasConflict) {
                throw new RuntimeException("Space is already reserved for this date/time");
            }
            
           
            LocalDate today = LocalDate.now();
            if (parkingPass.getReservationDate().equals(today) && 
                parkingPass.getValidFrom().isAfter(LocalDateTime.now())) {
                parkingSpaceService.updateParkingSpaceStatus(parkingPass.getSpace().getId(), ParkingStatus.RESERVED);
            }
        }
        
        return parkingPassRepository.save(parkingPass);
    }

    private boolean hasReservationConflict(Long spaceId, LocalDateTime validFrom, LocalDateTime validUntil, LocalDate reservationDate) {
        List<ParkingPass> allReservations = parkingPassRepository.findBySpaceId(spaceId);
        
        for (ParkingPass existingRes : allReservations) {
            if (existingRes.getId() != null && existingRes.getId().equals(spaceId)) {
                continue;
            }
            
            if (existingRes.getIsPermanent()) {
                return true;
            }
            
            LocalDateTime existingFrom = existingRes.getValidFrom();
            LocalDateTime existingUntil = existingRes.getValidUntil();
            
            if (existingFrom != null && existingUntil != null && validFrom != null && validUntil != null) {
                if (validFrom.isBefore(existingUntil) && validUntil.isAfter(existingFrom)) {
                    return true;
                }
            }
        }
        
        return false;
    }

    @Override
    public Optional<ParkingPass> getParkingPassById(Long id) {
        return parkingPassRepository.findById(id);
    }

    @Override
    public List<ParkingPass> getAllParkingPasses() {
        return parkingPassRepository.findAll();
    }

    @Override
    public List<ParkingPass> getParkingPassesByUser(Long userId) {
        return parkingPassRepository.findByIssuedById(userId);
    }

    @Override
    @Transactional
    public ParkingPass updateParkingPass(Long id, ParkingPass parkingPassDetails) {
        Optional<ParkingPass> existingPassOpt = parkingPassRepository.findById(id);
        if (existingPassOpt.isPresent()) {
            ParkingPass existingPass = existingPassOpt.get();
            
            if (!parkingPassDetails.getIsPermanent() && 
                parkingPassDetails.getSpace() != null && 
                parkingPassDetails.getValidFrom() != null) {
                
                LocalDate newDate = parkingPassDetails.getValidFrom().toLocalDate();
                if (!newDate.equals(existingPass.getReservationDate())) {
                    boolean hasConflict = hasReservationConflict(
                        parkingPassDetails.getSpace().getId(),
                        parkingPassDetails.getValidFrom(),
                        parkingPassDetails.getValidUntil(),
                        newDate
                    );
                    
                    if (hasConflict) {
                        throw new RuntimeException("Space is already reserved for the new date/time");
                    }
                    
                    existingPass.setReservationDate(newDate);
                }
            }
            
            existingPass.setVehicle(parkingPassDetails.getVehicle());
            existingPass.setIssuedBy(parkingPassDetails.getIssuedBy());
            existingPass.setValidFrom(parkingPassDetails.getValidFrom());
            existingPass.setValidUntil(parkingPassDetails.getValidUntil());
            existingPass.setZone(parkingPassDetails.getZone());
            existingPass.setSpace(parkingPassDetails.getSpace());
            existingPass.setIsPermanent(parkingPassDetails.getIsPermanent());
            
            return parkingPassRepository.save(existingPass);
        } else {
            throw new RuntimeException("ParkingPass not found");
        }
    }

    @Override
    @Transactional
    public void deleteParkingPass(Long id) {
        Optional<ParkingPass> passOpt = parkingPassRepository.findById(id);
        if (passOpt.isPresent()) {
            ParkingPass pass = passOpt.get();
            
            if (pass.getSpace() != null && !pass.getIsPermanent()) {
                LocalDate reservationDate = pass.getReservationDate();
                LocalDate today = LocalDate.now();
                
                if (reservationDate.equals(today)) {
                    parkingSpaceService.updateParkingSpaceStatus(pass.getSpace().getId(), ParkingStatus.FREE);
                }
            }
            
            parkingPassRepository.deleteById(id);
        }
    }

    @Override
    public List<ParkingPass> getParkingPassesByZoneId(Long zoneId) {
        return parkingPassRepository.findByZoneId(zoneId);
    }

    @Override
    public List<ParkingPass> getPermanentReservationsByUser(Long userId) {
        return parkingPassRepository.findByIssuedByIdAndIsPermanent(userId, true);
    }

    @Override
    public List<ParkingPass> getAllPermanentReservations() {
        return parkingPassRepository.findByIsPermanent(true);
    }
    
    @Override
    public List<ParkingPass> findBySpaceIdAndReservationDate(Long spaceId, LocalDate date) {
        return parkingPassRepository.findBySpaceIdAndReservationDate(spaceId, date);
    }
    
    @Override
    public List<ParkingPass> findBySpaceIdAndReservationDateBetween(Long spaceId, LocalDate startDate, LocalDate endDate) {
        return parkingPassRepository.findBySpaceIdAndReservationDateBetween(spaceId, startDate, endDate);
    }
    
    @Override
    public List<ParkingPass> findActiveReservationsForSpaceAtTime(Long spaceId, LocalDateTime currentTime) {
        return parkingPassRepository.findActiveReservationsForSpaceAtTime(spaceId, currentTime);
    }
    
    @Override
    public List<ParkingPass> findBySpaceId(Long spaceId) {
        return parkingPassRepository.findBySpaceId(spaceId);
    }
}