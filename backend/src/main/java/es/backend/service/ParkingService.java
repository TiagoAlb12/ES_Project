package es.backend.service;

import es.backend.dto.*;
import es.backend.entity.ParkingEntry;
import java.math.BigDecimal;

public interface ParkingService {
    
    ParkingEntry createEntry(PaymentAuthorizationRequest request, 
                            PaymentAuthorizationResponse authResponse);
    
    ParkingEntry processExit(String licensePlate, Long parkingZoneId);
    
    ParkingEntry getActiveEntry(String licensePlate);
    
    ParkingEntry getActiveEntryByPlateAndCard(String licensePlate, String cardLast4);
    
    BigDecimal calculateParkingFee(ParkingEntry entry, BigDecimal hourlyRate);
}