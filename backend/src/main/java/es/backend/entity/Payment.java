package es.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "payments")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Payment {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(unique = true, nullable = false)
    private String transactionId;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = true)
    private User user;
    
    @Column(nullable = false)
    private String licensePlate;
    
    @Column(nullable = false)
    private String zoneName;
    
    private String zoneLocation;
    
    @Column(nullable = false)
    private LocalDateTime entryTime;
    
    @Column(nullable = false)
    private LocalDateTime exitTime;
    
    @Column(nullable = false)
    private LocalDateTime timestamp;
    
    private String duration;
    
    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal hourlyRate;
    
    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal amount;
    
    @Column(nullable = false)
    private String paymentMethod;
    
    private String authorizationCode;
}