package es.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "parking_entries")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParkingEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String licensePlate;

    @Column(nullable = false)
    private Long parkingZoneId;

    @Column(nullable = false)
    private LocalDateTime entryTime;

    private LocalDateTime exitTime;

    @Column(nullable = false)
    private String transactionId;

    @Column(nullable = false)
    private String authorizationCode;

    @Column(nullable = false)
    private BigDecimal holdAmount;

    private BigDecimal finalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EntryStatus status;

    private String captureTransactionId;

    @Column(nullable = false, length = 4)
    private String cardLast4;

    public enum EntryStatus {
        ACTIVE, COMPLETED, CANCELLED, EXPIRED
    }
}
