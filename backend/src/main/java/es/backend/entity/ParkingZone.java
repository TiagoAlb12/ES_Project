package es.backend.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "parking_zones")  
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParkingZone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    @NotBlank(message = "Zone name is required")
    private String name;

    @Column(nullable = false)
    @NotBlank(message = "Location is required")
    private String location;

    @Column(nullable = true)
    private Double latitude;

    @Column(nullable = true)
    private Double longitude;

    @Column(nullable = false)
    @Positive(message = "Capacity must be positive")
    private Integer capacity;

    @Column(nullable = true)
    private Double hourlyRate;

    @Column(nullable = true)
    private Double dailyRate;

    @Column(nullable = true)
    private String openTime;

    @Column(nullable = true)
    private String closeTime;

    @OneToMany(mappedBy = "zone", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Builder.Default
    private List<ParkingSpace> spaces = new ArrayList<>();

    public void generateSpaces() {
        spaces.clear();

        if (capacity == null || capacity <= 0) {
            return;
        }

        for (int i = 1; i <= capacity; i++) {
            ParkingSpace space = ParkingSpace.builder()
                    .number("Space " + i)
                    .status(es.backend.enums.ParkingStatus.FREE)
                    .zone(this)
                    .build();
            spaces.add(space);
        }
    }

    @Transient
    private Long totalSpaces;

    @Transient
    private Long availableSpaces;

    public void updateTransientCounts() {
        this.totalSpaces = (long) spaces.size();
        this.availableSpaces = spaces.stream()
            .filter(space -> space.getStatus() == es.backend.enums.ParkingStatus.FREE)
            .count();
    }
}