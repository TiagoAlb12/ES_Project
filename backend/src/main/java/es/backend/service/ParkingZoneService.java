package es.backend.service;

import es.backend.entity.ParkingZone;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ParkingZoneService {
    ParkingZone createParkingZone(ParkingZone parkingZone);
    List<ParkingZone> getAllParkingZones();
    Optional<ParkingZone> getParkingZoneById(Long id);
    ParkingZone updateParkingZone(Long id, ParkingZone zoneDetails);
    void deleteParkingZone(Long id);
    ParkingZone toggleSpaceAvailability(Long zoneId, int spaceNumber);
    
    boolean isZoneOpen(ParkingZone zone);
    boolean isTimeWithinOperatingHours(LocalDateTime dateTime, ParkingZone zone);
}