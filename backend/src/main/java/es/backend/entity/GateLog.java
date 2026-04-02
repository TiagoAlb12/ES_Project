package es.backend.entity;

import es.backend.enums.GateAction;
import es.backend.enums.ActionType;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "gate_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GateLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GateAction gateAction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ActionType actionType;

    @Column(nullable = false)
    private Long parkingZoneId;

    @Column(nullable = true)
    private String licensePlate;

    @Column(nullable = true)
    private String userId;

    @Column(nullable = true)
    private String triggeredBy;

    @Column(nullable = true)
    private String reason;
}
