package es.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PermanentParkingPassRequest {
    private Long vehicleId;
    private Long zoneId;
    private Long spaceId;
    private LocalDateTime validFrom;
}