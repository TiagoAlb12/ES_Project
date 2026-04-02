package es.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "parking_passes")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class ParkingPass {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "issued_by_id")
    private User issuedBy;
    
    @Column(nullable = false)
    private LocalDateTime validFrom;
    
    @Column(nullable = false)
    private LocalDateTime validUntil;
    
    @Column(nullable = false)
    private LocalDate reservationDate; // ✨ NEW: Store just the date of reservation
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zone_id")
    private ParkingZone zone;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "space_id")
    private ParkingSpace space;
    
    @Builder.Default
    @Column(nullable = false)
    private Boolean isPermanent = false;
    
    @Column(name = "payment_confirmed_at")
    private LocalDateTime paymentConfirmedAt;
    
    @Column(name = "created_at")
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
    
    @Column(name = "updated_at")
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
    
    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
    
    public boolean isPaymentConfirmed() {
        return paymentConfirmedAt != null;
    }
    
    public boolean isCurrentlyActive() {
        LocalDateTime now = LocalDateTime.now();
        return validFrom != null && 
               validUntil != null &&
               !now.isBefore(validFrom) && 
               now.isBefore(validUntil);
    }
    
    public boolean isFutureReservation() {
        LocalDateTime now = LocalDateTime.now();
        return validFrom != null && now.isBefore(validFrom);
    }
    
    @Transient
    public LocalDate getReservationLocalDate() {
        if (validFrom != null) {
            return validFrom.toLocalDate();
        }
        return null;
    }
}