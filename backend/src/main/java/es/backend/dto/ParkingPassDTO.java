package es.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ParkingPassDTO {
    private Long id;
    private VehicleDTO vehicle;
    private UserDTO issuedBy;
    private LocalDateTime validFrom;
    private LocalDateTime validUntil;
    private ParkingZoneDTO zone;
    private ParkingSpaceDTO space;
    private Boolean isPermanent;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleDTO {
        private Long id;
        private String licensePlate;
        private String make;
        private String model;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserDTO {
        private Long id;
        private String email;
        private String firstName;
        private String lastName;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ParkingZoneDTO {
        private Long id;
        private String name;
        private String location;
        private Double hourlyRate;
        private String openTime;
        private String closeTime;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ParkingSpaceDTO {
        private Long id;
        private String number;
        private String status;
    }
}