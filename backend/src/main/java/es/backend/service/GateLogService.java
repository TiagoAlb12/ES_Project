package es.backend.service;

import es.backend.entity.GateLog;
import es.backend.enums.ActionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface GateLogService {
    
  
    GateLog logEntryOpen(Long parkingZoneId, String licensePlate, String userId);
    
   
    GateLog logEntryClose(Long parkingZoneId, String licensePlate, String userId);
    
   
    GateLog logExitOpen(Long parkingZoneId, String licensePlate, String userId);
    
    
    GateLog logExitClose(Long parkingZoneId, String licensePlate, String userId);
    
   
    GateLog logManualOpen(Long parkingZoneId, String triggeredBy, String reason);
    
    
    Page<GateLog> getGateLogs(Long parkingZoneId, 
                               ActionType actionType, 
                               LocalDateTime startDate, 
                               LocalDateTime endDate, 
                               String licensePlate, 
                               Pageable pageable);
}
