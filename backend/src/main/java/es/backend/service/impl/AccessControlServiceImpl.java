package es.backend.service.impl;

import es.backend.entity.AccessControl;
import es.backend.repositories.AccessControlRepository;
import es.backend.service.AccessControlService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class AccessControlServiceImpl implements AccessControlService {

    private final AccessControlRepository accessControlRepository;
    private final Tracer tracer;

    public AccessControlServiceImpl(AccessControlRepository accessControlRepository, Tracer tracer) {
        this.accessControlRepository = accessControlRepository;
        this.tracer = tracer;
    }

    @Override
    public AccessControl createAccessControl(AccessControl accessControl) {
        Span span = tracer.spanBuilder("AccessControlService.createAccessControl").startSpan();
        try {
            if (accessControl.getVehicle() != null) {
                span.setAttribute("vehicle.id", accessControl.getVehicle().getId());
            }
            span.setAttribute("access.eventType", String.valueOf(accessControl.getEventType()));
            span.setAttribute("access.validatedBy", String.valueOf(accessControl.getValidatedBy()));
            AccessControl saved = accessControlRepository.save(accessControl);
            span.setAttribute("access.id", saved.getId());
            return saved;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error creating access control");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<AccessControl> getAccessControlById(Long id) {
        Span span = tracer.spanBuilder("AccessControlService.getAccessControlById").startSpan();
        try {
            span.setAttribute("access.id", id);
            return accessControlRepository.findById(id);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error getting access control by id");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<AccessControl> getLastAccessByVehicle(Long vehicleId) {
        Span span = tracer.spanBuilder("AccessControlService.getLastAccessByVehicle").startSpan();
        try {
            span.setAttribute("vehicle.id", vehicleId);
            List<AccessControl> records = accessControlRepository.findByVehicleIdOrderByTimestampDesc(vehicleId);
            span.setAttribute("access.records_count", records.size());
            return records.isEmpty() ? Optional.empty() : Optional.of(records.get(0));
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error getting last access by vehicle");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public List<AccessControl> getAllAccessControls() {
        Span span = tracer.spanBuilder("AccessControlService.getAllAccessControls").startSpan();
        try {
            List<AccessControl> all = accessControlRepository.findAll();
            span.setAttribute("access.count", all.size());
            return all;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error getting all access controls");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public List<AccessControl> getAccessControlsByVehicle(Long vehicleId) {
        Span span = tracer.spanBuilder("AccessControlService.getAccessControlsByVehicle").startSpan();
        try {
            span.setAttribute("vehicle.id", vehicleId);
            List<AccessControl> list = accessControlRepository.findByVehicleId(vehicleId);
            span.setAttribute("access.count", list.size());
            return list;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error getting access controls by vehicle");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public AccessControl updateAccessControl(Long id, AccessControl accessControl) {
        Span span = tracer.spanBuilder("AccessControlService.updateAccessControl").startSpan();
        try {
            span.setAttribute("access.id", id);
            return accessControlRepository.findById(id)
                    .map(existing -> {
                        existing.setTimestamp(accessControl.getTimestamp());
                        existing.setEventType(accessControl.getEventType());
                        existing.setValidatedBy(accessControl.getValidatedBy());
                        existing.setVehicle(accessControl.getVehicle());
                        return accessControlRepository.save(existing);
                    })
                    .orElseThrow(() -> new RuntimeException("AccessControl not found"));
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error updating access control");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public void deleteAccessControl(Long id) {
        Span span = tracer.spanBuilder("AccessControlService.deleteAccessControl").startSpan();
        try {
            span.setAttribute("access.id", id);
            accessControlRepository.deleteById(id);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error deleting access control");
            throw e;
        } finally {
            span.end();
        }
    }
}
