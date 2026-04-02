package es.backend.service.impl;

import es.backend.entity.ParkingSpace;
import es.backend.enums.ParkingStatus;
import es.backend.repositories.ParkingSpaceRepository;
import es.backend.service.ParkingSpaceService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ParkingSpaceImpl implements ParkingSpaceService {

    private final ParkingSpaceRepository parkingSpaceRepository;
    private final Tracer tracer;

    public ParkingSpaceImpl(ParkingSpaceRepository parkingSpaceRepository, Tracer tracer) {
        this.parkingSpaceRepository = parkingSpaceRepository;
        this.tracer = tracer;
    }

    @Override
    public ParkingSpace createParkingSpace(ParkingSpace parkingSpace) {
        Span span = tracer.spanBuilder("ParkingSpaceService.createParkingSpace").startSpan();
        try {
            span.setAttribute("parking_space.number", parkingSpace.getNumber());
            span.setAttribute("parking_space.status", String.valueOf(parkingSpace.getStatus()));

            ParkingSpace saved = parkingSpaceRepository.save(parkingSpace);
            span.setAttribute("parking_space.id", saved.getId());
            span.setStatus(StatusCode.OK);
            return saved;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error creating parking space");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public List<ParkingSpace> getAllParkingSpaces() {
        Span span = tracer.spanBuilder("ParkingSpaceService.getAllParkingSpaces").startSpan();
        try {
            List<ParkingSpace> spaces = parkingSpaceRepository.findAll();
            span.setAttribute("parking_space.count", spaces.size());
            span.setStatus(StatusCode.OK);
            return spaces;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching parking spaces");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<ParkingSpace> getParkingSpaceById(Long id) {
        Span span = tracer.spanBuilder("ParkingSpaceService.getParkingSpaceById").startSpan();
        try {
            span.setAttribute("parking_space.id", id);
            Optional<ParkingSpace> space = parkingSpaceRepository.findById(id);
            span.setStatus(space.isPresent() ? StatusCode.OK : StatusCode.ERROR);
            return space;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching parking space by id");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public ParkingSpace updateParkingSpace(Long id, ParkingSpace parkingSpace) {
        Span span = tracer.spanBuilder("ParkingSpaceService.updateParkingSpace").startSpan();
        try {
            span.setAttribute("parking_space.id", id);
            span.setAttribute("parking_space.new_number", parkingSpace.getNumber());

            Optional<ParkingSpace> existingOpt = parkingSpaceRepository.findById(id);
            if (existingOpt.isEmpty()) {
                span.setStatus(StatusCode.ERROR, "ParkingSpace not found");
                throw new RuntimeException("ParkingSpace not found");
            }

            ParkingSpace existing = existingOpt.get();
            existing.setNumber(parkingSpace.getNumber());
            existing.setStatus(parkingSpace.getStatus());

            ParkingSpace updated = parkingSpaceRepository.save(existing);
            span.setStatus(StatusCode.OK);
            return updated;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error updating parking space");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public ParkingSpace updateParkingSpaceStatus(Long id, ParkingStatus status) {
        Span span = tracer.spanBuilder("ParkingSpaceService.updateParkingSpaceStatus").startSpan();
        try {
            span.setAttribute("parking_space.id", id);
            span.setAttribute("parking_space.new_status", String.valueOf(status));

            Optional<ParkingSpace> existingOpt = parkingSpaceRepository.findById(id);
            if (existingOpt.isEmpty()) {
                span.setStatus(StatusCode.ERROR, "ParkingSpace not found");
                throw new RuntimeException("ParkingSpace not found");
            }

            ParkingSpace existing = existingOpt.get();
            existing.setStatus(status);

            ParkingSpace updated = parkingSpaceRepository.save(existing);
            span.setStatus(StatusCode.OK);
            return updated;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error updating parking space status");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public void deleteParkingSpace(Long id) {
        Span span = tracer.spanBuilder("ParkingSpaceService.deleteParkingSpace").startSpan();
        try {
            span.setAttribute("parking_space.id", id);
            parkingSpaceRepository.deleteById(id);
            span.setStatus(StatusCode.OK);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error deleting parking space");
            throw e;
        } finally {
            span.end();
        }
    }
}
