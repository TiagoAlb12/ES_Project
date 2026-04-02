package es.backend.entity;

import es.backend.enums.EventType;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccessControl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    private LocalDateTime timestamp;

    @Enumerated(EnumType.STRING)
    private EventType eventType; 

    @ManyToOne
    @JoinColumn(name = "validated_by_id")
    private User validatedBy;
}

