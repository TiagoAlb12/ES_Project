package es.backend.service;

import java.util.List;
import java.util.Optional;

import es.backend.entity.ParkingSpace;
import es.backend.enums.ParkingStatus;

public interface ParkingSpaceService {
    Optional<ParkingSpace> getParkingSpaceById(Long id);
    List<ParkingSpace> getAllParkingSpaces();
    ParkingSpace createParkingSpace(ParkingSpace parkingSpace);
    ParkingSpace updateParkingSpace(Long id, ParkingSpace parkingSpace);
    ParkingSpace updateParkingSpaceStatus(Long id, ParkingStatus status);
    void deleteParkingSpace(Long id);
}