package es.backend.service.impl;

import es.backend.entity.GateLog;
import es.backend.enums.ActionType;
import es.backend.enums.GateAction;
import es.backend.repositories.GateLogRepository;
import es.backend.service.GateLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@Slf4j
public class GateLogServiceImpl implements GateLogService {

    private final GateLogRepository gateLogRepository;

    public GateLogServiceImpl(GateLogRepository gateLogRepository) {
        this.gateLogRepository = gateLogRepository;
    }

    @Override
    @Transactional
    public GateLog logEntryOpen(Long parkingZoneId, String licensePlate, String userId) {
        log.info("🚪 Gate OPENING for ENTRY - Zone: {}, Plate: {}, User: {}", parkingZoneId, licensePlate, userId);
        
        GateLog log = GateLog.builder()
                .timestamp(LocalDateTime.now(ZoneId.of("Europe/Lisbon")))
                .gateAction(GateAction.OPEN)
                .actionType(ActionType.ENTRY_AUTO)
                .parkingZoneId(parkingZoneId)
                .licensePlate(licensePlate)
                .userId(userId)
                .build();
        
        return gateLogRepository.save(log);
    }

    @Override
    @Transactional
    public GateLog logEntryClose(Long parkingZoneId, String licensePlate, String userId) {
        log.info("🚪 Gate CLOSING after ENTRY - Zone: {}, Plate: {}, User: {}", parkingZoneId, licensePlate, userId);
        
        GateLog log = GateLog.builder()
                .timestamp(LocalDateTime.now(ZoneId.of("Europe/Lisbon")))
                .gateAction(GateAction.CLOSE)
                .actionType(ActionType.ENTRY_AUTO)
                .parkingZoneId(parkingZoneId)
                .licensePlate(licensePlate)
                .userId(userId)
                .build();
        
        return gateLogRepository.save(log);
    }

    @Override
    @Transactional
    public GateLog logExitOpen(Long parkingZoneId, String licensePlate, String userId) {
        log.info("🚪 Gate OPENING for EXIT - Zone: {}, Plate: {}, User: {}", parkingZoneId, licensePlate, userId);
        
        GateLog log = GateLog.builder()
                .timestamp(LocalDateTime.now(ZoneId.of("Europe/Lisbon")))
                .gateAction(GateAction.OPEN)
                .actionType(ActionType.EXIT_AUTO)
                .parkingZoneId(parkingZoneId)
                .licensePlate(licensePlate)
                .userId(userId)
                .build();
        
        return gateLogRepository.save(log);
    }

    @Override
    @Transactional
    public GateLog logExitClose(Long parkingZoneId, String licensePlate, String userId) {
        log.info("🚪 Gate CLOSING after EXIT - Zone: {}, Plate: {}, User: {}", parkingZoneId, licensePlate, userId);
        
        GateLog log = GateLog.builder()
                .timestamp(LocalDateTime.now(ZoneId.of("Europe/Lisbon")))
                .gateAction(GateAction.CLOSE)
                .actionType(ActionType.EXIT_AUTO)
                .parkingZoneId(parkingZoneId)
                .licensePlate(licensePlate)
                .userId(userId)
                .build();
        
        return gateLogRepository.save(log);
    }

    @Override
    @Transactional
    public GateLog logManualOpen(Long parkingZoneId, String triggeredBy, String reason) {
        log.info("🚪 Gate MANUAL OPEN - Zone: {}, Admin: {}, Reason: {}", parkingZoneId, triggeredBy, reason);
        
        GateLog log = GateLog.builder()
                .timestamp(LocalDateTime.now(ZoneId.of("Europe/Lisbon")))
                .gateAction(GateAction.OPEN)
                .actionType(ActionType.MANUAL)
                .parkingZoneId(parkingZoneId)
                .triggeredBy(triggeredBy)
                .reason(reason)
                .build();
        
        return gateLogRepository.save(log);
    }

    @Override
    public Page<GateLog> getGateLogs(Long parkingZoneId, 
                                      ActionType actionType, 
                                      LocalDateTime startDate, 
                                      LocalDateTime endDate, 
                                      String licensePlate, 
                                      Pageable pageable) {
        
        Specification<GateLog> spec = (root, query, cb) -> cb.conjunction();
        
        if (parkingZoneId != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("parkingZoneId"), parkingZoneId));
        }
        
        if (actionType != null) {
            spec = spec.and((root, query, cb) -> 
                cb.equal(root.get("actionType"), actionType));
        }
        
        if (startDate != null) {
            spec = spec.and((root, query, cb) -> 
                cb.greaterThanOrEqualTo(root.get("timestamp"), startDate));
        }
        
        if (endDate != null) {
            spec = spec.and((root, query, cb) -> 
                cb.lessThanOrEqualTo(root.get("timestamp"), endDate));
        }
        
        if (licensePlate != null && !licensePlate.isBlank()) {
            String normalizedPlate = licensePlate.replaceAll("-", "").toUpperCase();
            spec = spec.and((root, query, cb) -> 
                cb.like(root.get("licensePlate"), "%" + normalizedPlate + "%"));
        }
        
        return gateLogRepository.findAll(spec, pageable);
    }
}
