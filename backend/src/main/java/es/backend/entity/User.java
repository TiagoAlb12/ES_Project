package es.backend.entity;

import es.backend.enums.SubscriptionPlan;
import es.backend.enums.UserRole;
import jakarta.persistence.*;
import lombok.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
@Table(name = "users")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String name;
    
    @Column(unique = true)
    private String email;
    
    private String password;
    
    @Enumerated(EnumType.STRING)
    private UserRole role;
    
    @Column(precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal balance = BigDecimal.ZERO;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JsonIgnore
    private Subscription subscription;
    
    @Column(unique = true)
    private String keycloakId;
    
    @OneToMany(mappedBy = "owner", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Vehicle> vehicles;


    public boolean hasActiveSubscription() {
        return subscription != null && 
               subscription.getIsActive() && 
               subscription.getEndDate() != null && 
               subscription.getEndDate().isAfter(LocalDateTime.now());
    }

    public boolean hasPremiumSubscription() {
        return subscription != null && 
               subscription.getIsActive() && 
               subscription.getEndDate() != null && 
               subscription.getEndDate().isAfter(LocalDateTime.now()) &&
               (subscription.getPlan() == SubscriptionPlan.PREMIUM || 
                subscription.getPlan() == SubscriptionPlan.ENTERPRISE);
    }
}