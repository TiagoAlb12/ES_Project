package es.backend.service;

import es.backend.entity.ParkingPass;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ParkingPassService {
    ParkingPass createParkingPass(ParkingPass parkingPass);
    Optional<ParkingPass> getParkingPassById(Long id);
    List<ParkingPass> getAllParkingPasses();
    List<ParkingPass> getParkingPassesByUser(Long userId);
    ParkingPass updateParkingPass(Long id, ParkingPass parkingPassDetails);
    void deleteParkingPass(Long id);
    List<ParkingPass> getParkingPassesByZoneId(Long zoneId);
    List<ParkingPass> getPermanentReservationsByUser(Long userId);
    List<ParkingPass> getAllPermanentReservations();
    
    List<ParkingPass> findBySpaceIdAndReservationDate(Long spaceId, LocalDate date);
    List<ParkingPass> findBySpaceIdAndReservationDateBetween(Long spaceId, LocalDate startDate, LocalDate endDate);
    List<ParkingPass> findActiveReservationsForSpaceAtTime(Long spaceId, LocalDateTime currentTime);
    List<ParkingPass> findBySpaceId(Long spaceId);
}