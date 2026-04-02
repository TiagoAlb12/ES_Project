package es.backend.service.impl;

import es.backend.entity.ParkingSpace;
import es.backend.entity.ParkingZone;
import es.backend.enums.ParkingStatus;
import es.backend.repositories.ParkingZoneRepository;
import es.backend.service.ParkingSpaceService;
import es.backend.service.ParkingZoneService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class ParkingZoneServiceImpl implements ParkingZoneService {

    private final ParkingZoneRepository parkingZoneRepository;
    private final ParkingSpaceService parkingSpaceService;
    private final Tracer tracer;
    private static final Logger log = LoggerFactory.getLogger(ParkingZoneServiceImpl.class);

    public ParkingZoneServiceImpl(ParkingZoneRepository parkingZoneRepository,
                                  ParkingSpaceService parkingSpaceService,
                                  Tracer tracer) {
        this.parkingZoneRepository = parkingZoneRepository;
        this.parkingSpaceService = parkingSpaceService;
        this.tracer = tracer;
    }

    @Override
    @Transactional
    public ParkingZone createParkingZone(ParkingZone parkingZone) {
        Span span = tracer.spanBuilder("ParkingZoneService.createParkingZone").startSpan();
        try {
            span.setAttribute("zone.name", parkingZone.getName());
            span.setAttribute("zone.capacity", parkingZone.getCapacity());
            span.setAttribute("zone.location", parkingZone.getLocation());

            ParkingZone savedZone = parkingZoneRepository.save(parkingZone);

            List<ParkingSpace> spaces = new ArrayList<>();
            for (int i = 1; i <= parkingZone.getCapacity(); i++) {
                ParkingSpace space = ParkingSpace.builder()
                        .number("Space " + i)
                        .status(ParkingStatus.FREE)
                        .zone(savedZone)
                        .build();
                spaces.add(parkingSpaceService.createParkingSpace(space));
            }

            savedZone.setSpaces(spaces);
            span.setAttribute("zone.spaces_created", spaces.size());
            span.setStatus(StatusCode.OK);
            return savedZone;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error creating parking zone");
            throw e;
        } finally {
            span.end();
        }
    }

    @Transactional(readOnly = true)
    @Override
    public List<ParkingZone> getAllParkingZones() {
        Span span = tracer.spanBuilder("ParkingZoneService.getAllParkingZones").startSpan();
        try {
            List<ParkingZone> zones = parkingZoneRepository.findAll();
            zones.forEach(ParkingZone::updateTransientCounts);
            span.setAttribute("zones.count", zones.size());
            span.setStatus(StatusCode.OK);
            return zones;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching parking zones");
            throw e;
        } finally {
            span.end();
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<ParkingZone> getParkingZoneById(Long id) {
        Span span = tracer.spanBuilder("ParkingZoneService.getParkingZoneById").startSpan();
        try {
            span.setAttribute("zone.id", id);
            Optional<ParkingZone> zone = parkingZoneRepository.findById(id);
            zone.ifPresent(ParkingZone::updateTransientCounts);
            span.setStatus(zone.isPresent() ? StatusCode.OK : StatusCode.ERROR);
            return zone;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching parking zone by id");
            throw e;
        } finally {
            span.end();
        }
    }

    @Transactional
    @Override
    public ParkingZone updateParkingZone(Long id, ParkingZone zoneDetails) {
        Span span = tracer.spanBuilder("ParkingZoneService.updateParkingZone").startSpan();
        try {
            span.setAttribute("zone.id", id);
            span.setAttribute("zone.new_name", zoneDetails.getName());
            span.setAttribute("zone.new_capacity", zoneDetails.getCapacity());

            ParkingZone existing = parkingZoneRepository.findById(id)
                    .orElseThrow(() -> {
                        span.setStatus(StatusCode.ERROR, "Parking zone not found");
                        return new EntityNotFoundException("Parking zone not found with id: " + id);
                    });

            existing.setName(zoneDetails.getName());
            existing.setLocation(zoneDetails.getLocation());
            existing.setLatitude(zoneDetails.getLatitude());
            existing.setLongitude(zoneDetails.getLongitude());
            existing.setCapacity(zoneDetails.getCapacity());
            existing.setOpenTime(zoneDetails.getOpenTime());
            existing.setCloseTime(zoneDetails.getCloseTime());
            existing.generateSpaces();

            ParkingZone updated = parkingZoneRepository.save(existing);
            updated.updateTransientCounts();
            span.setStatus(StatusCode.OK);
            return updated;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error updating parking zone");
            throw e;
        } finally {
            span.end();
        }
    }

    @Transactional
    @Override
    public void deleteParkingZone(Long id) {
        Span span = tracer.spanBuilder("ParkingZoneService.deleteParkingZone").startSpan();
        try {
            span.setAttribute("zone.id", id);
            if (!parkingZoneRepository.existsById(id)) {
                span.setStatus(StatusCode.ERROR, "Parking zone not found");
                throw new EntityNotFoundException("Parking zone not found with id: " + id);
            }
            parkingZoneRepository.deleteById(id);
            span.setStatus(StatusCode.OK);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error deleting parking zone");
            throw e;
        } finally {
            span.end();
        }
    }

    @Transactional
    @Override
    public ParkingZone toggleSpaceAvailability(Long zoneId, int spaceNumber) {
        Span span = tracer.spanBuilder("ParkingZoneService.toggleSpaceAvailability").startSpan();
        try {
            span.setAttribute("zone.id", zoneId);
            span.setAttribute("space.number", spaceNumber);

            ParkingZone zone = parkingZoneRepository.findById(zoneId)
                    .orElseThrow(() -> new EntityNotFoundException("Parking zone not found with id: " + zoneId));

            ParkingSpace space = zone.getSpaces().stream()
                    .filter(s -> s.getNumber().equals("Space " + spaceNumber))
                    .findFirst()
                    .orElseThrow(() -> new EntityNotFoundException(
                            "Space number " + spaceNumber + " not found in zone " + zone.getName()
                    ));

            if (space.getStatus() == ParkingStatus.FREE) {
                space.setStatus(ParkingStatus.OCCUPIED);
            } else {
                space.setStatus(ParkingStatus.FREE);
            }

            span.setAttribute("space.new_status", String.valueOf(space.getStatus()));

            ParkingZone updated = parkingZoneRepository.save(zone);
            updated.updateTransientCounts();

            span.setStatus(StatusCode.OK);
            return updated;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error toggling space availability");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public boolean isZoneOpen(ParkingZone zone) {
        if (zone.getOpenTime() == null || zone.getCloseTime() == null) {
            return true; 
        }

        try {
            LocalTime currentTime = LocalTime.now();
            LocalTime openTime = LocalTime.parse(zone.getOpenTime());
            LocalTime closeTime = LocalTime.parse(zone.getCloseTime());

            if (closeTime.isBefore(openTime)) {
                return currentTime.isAfter(openTime) || currentTime.isBefore(closeTime);
            } else {
                return !currentTime.isBefore(openTime) && !currentTime.isAfter(closeTime);
            }
        } catch (DateTimeParseException e) {
            log.warn("Invalid time format in parking zone {}: openTime={}, closeTime={}", 
                zone.getId(), zone.getOpenTime(), zone.getCloseTime());
            return true; 
        }
    }

    @Override
    public boolean isTimeWithinOperatingHours(LocalDateTime dateTime, ParkingZone zone) {
        if (zone.getOpenTime() == null || zone.getCloseTime() == null) {
            return true; 
        }

        try {
            LocalTime reservationTime = dateTime.toLocalTime();
            LocalTime openTime = LocalTime.parse(zone.getOpenTime());
            LocalTime closeTime = LocalTime.parse(zone.getCloseTime());

            if (closeTime.isBefore(openTime)) {
                return reservationTime.isAfter(openTime) || reservationTime.isBefore(closeTime);
            } else {
                return !reservationTime.isBefore(openTime) && !reservationTime.isAfter(closeTime);
            }
        } catch (DateTimeParseException e) {
            log.warn("Invalid time format in parking zone {}: openTime={}, closeTime={}", 
                zone.getId(), zone.getOpenTime(), zone.getCloseTime());
            return true; 
        }
    }
}