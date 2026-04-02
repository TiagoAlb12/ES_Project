package es.backend.unit.entity;

import es.backend.entity.User;
import es.backend.entity.Vehicle;
import es.backend.entity.Subscription;
import es.backend.enums.UserRole;
import es.backend.enums.SubscriptionPlan;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UserTest {

    @Test
    void shouldCreateUserAndAccessFields() {
        Vehicle v1 = new Vehicle();
        v1.setId(1L);
        v1.setLicensePlate("AA-00-AA");

        Vehicle v2 = new Vehicle();
        v2.setId(2L);
        v2.setLicensePlate("BB-11-BB");

        User user = new User();
        user.setId(10L);
        user.setName("Alice");
        user.setEmail("alice@example.com");
        user.setPassword("secret123");
        user.setRole(UserRole.ADMIN);
        user.setBalance(new BigDecimal("100.50"));
        user.setVehicles(List.of(v1, v2));
        user.setKeycloakId("keycloak-123");

        assertAll("User fields",
                () -> assertEquals(10L, user.getId()),
                () -> assertEquals("Alice", user.getName()),
                () -> assertEquals("alice@example.com", user.getEmail()),
                () -> assertEquals("secret123", user.getPassword()),
                () -> assertEquals(UserRole.ADMIN, user.getRole()),
                () -> assertEquals(new BigDecimal("100.50"), user.getBalance()),
                () -> assertEquals("keycloak-123", user.getKeycloakId()),
                () -> assertEquals(2, user.getVehicles().size()),
                () -> assertEquals("AA-00-AA", user.getVehicles().get(0).getLicensePlate())
        );
    }

    @Test
    void shouldBuildUserWithBuilder() {
        Vehicle v = Vehicle.builder().id(3L).licensePlate("CC-22-CC").build();

        User user = User.builder()
                .id(20L)
                .name("Bob")
                .email("bob@mail.com")
                .password("1234")
                .role(UserRole.REGISTERED)
                .balance(new BigDecimal("50.00"))
                .keycloakId("keycloak-456")
                .vehicles(List.of(v))
                .build();

        assertAll("Builder check",
                () -> assertEquals("Bob", user.getName()),
                () -> assertEquals("bob@mail.com", user.getEmail()),
                () -> assertEquals("1234", user.getPassword()),
                () -> assertEquals(UserRole.REGISTERED, user.getRole()),
                () -> assertEquals(new BigDecimal("50.00"), user.getBalance()),
                () -> assertEquals("keycloak-456", user.getKeycloakId()),
                () -> assertEquals(1, user.getVehicles().size())
        );
    }

    @Test
    void shouldTestEqualsAndHashCode() {
        User u1 = User.builder().id(1L).email("test@mail.com").build();
        User u2 = User.builder().id(1L).email("test@mail.com").build();
        User u3 = User.builder().id(2L).email("other@mail.com").build();

        assertAll("Equals & hashCode",
                () -> assertEquals(u1, u2),
                () -> assertEquals(u1.hashCode(), u2.hashCode()),
                () -> assertNotEquals(u1, u3),
                () -> assertNotEquals(u1.hashCode(), u3.hashCode())
        );
    }

    @Test
    void shouldTestToStringContainsKeyInfo() {
        User user = User.builder()
                .id(30L)
                .name("Charlie")
                .email("charlie@example.com")
                .role(UserRole.VISITOR)
                .balance(new BigDecimal("75.00"))
                .build();

        String str = user.toString();
        assertAll("toString",
                () -> assertTrue(str.contains("Charlie")),
                () -> assertTrue(str.contains("charlie@example.com")),
                () -> assertTrue(str.contains("VISITOR"))
        );
    }

    @Test
    void shouldCreateUserUsingAllArgsConstructor() {
        Vehicle v = Vehicle.builder().id(5L).licensePlate("DD-33-DD").build();
        User user = new User(
                99L,
                "David",
                "david@mail.com",
                "pass99",
                UserRole.SECURITY,
                new BigDecimal("200.00"),
                null,
                "keycloak-789",
                List.of(v)
        );

        assertAll("AllArgsConstructor",
                () -> assertEquals(99L, user.getId()),
                () -> assertEquals("David", user.getName()),
                () -> assertEquals("david@mail.com", user.getEmail()),
                () -> assertEquals("pass99", user.getPassword()),
                () -> assertEquals(UserRole.SECURITY, user.getRole()),
                () -> assertEquals(new BigDecimal("200.00"), user.getBalance()),
                () -> assertEquals("keycloak-789", user.getKeycloakId()),
                () -> assertEquals("DD-33-DD", user.getVehicles().get(0).getLicensePlate())
        );
    }

    @Test
    void shouldHandleNullVehicleListSafely() {
        User user = new User();
        user.setVehicles(null);
        assertNull(user.getVehicles());

        user.setVehicles(List.of());
        assertTrue(user.getVehicles().isEmpty());
    }

    @Test
    void shouldAllowAddingVehiclesToExistingUser() {
        User user = new User();
        user.setVehicles(new java.util.ArrayList<>());

        Vehicle v = new Vehicle();
        v.setLicensePlate("ZZ-99-ZZ");
        user.getVehicles().add(v);

        assertEquals(1, user.getVehicles().size());
        assertEquals("ZZ-99-ZZ", user.getVehicles().get(0).getLicensePlate());
    }

    @Test
    void shouldHaveDefaultBalanceWhenBuilt() {
        User user = User.builder()
                .name("Test")
                .email("test@mail.com")
                .build();

        assertEquals(BigDecimal.ZERO, user.getBalance());
    }

    @Test
    void shouldCheckSubscriptionMethodsAllScenarios() {
        User user = User.builder().build();

        // Caso 1: sem subscrição
        assertFalse(user.hasActiveSubscription());
        assertFalse(user.hasPremiumSubscription());

        // Caso 2: subscrição inativa
        Subscription inactive = Subscription.builder()
                .isActive(false)
                .endDate(LocalDateTime.now().plusDays(10))
                .plan(SubscriptionPlan.BASIC)
                .build();
        user.setSubscription(inactive);
        assertFalse(user.hasActiveSubscription());
        assertFalse(user.hasPremiumSubscription());

        // Caso 3: subscrição expirada
        Subscription expired = Subscription.builder()
                .isActive(true)
                .endDate(LocalDateTime.now().minusDays(1))
                .plan(SubscriptionPlan.PREMIUM)
                .build();
        user.setSubscription(expired);
        assertFalse(user.hasActiveSubscription());
        assertFalse(user.hasPremiumSubscription());

        // Caso 4: ativa mas plano BASIC
        Subscription basicActive = Subscription.builder()
                .isActive(true)
                .endDate(LocalDateTime.now().plusDays(10))
                .plan(SubscriptionPlan.BASIC)
                .build();
        user.setSubscription(basicActive);
        assertTrue(user.hasActiveSubscription());
        assertFalse(user.hasPremiumSubscription(), "Plano BASIC não é premium");

        // Caso 5: ativa e plano PREMIUM
        Subscription premium = Subscription.builder()
                .isActive(true)
                .endDate(LocalDateTime.now().plusDays(10))
                .plan(SubscriptionPlan.PREMIUM)
                .build();
        user.setSubscription(premium);
        assertTrue(user.hasActiveSubscription());
        assertTrue(user.hasPremiumSubscription());

        // Caso 6: ativa e plano ENTERPRISE
        Subscription enterprise = Subscription.builder()
                .isActive(true)
                .endDate(LocalDateTime.now().plusDays(20))
                .plan(SubscriptionPlan.ENTERPRISE)
                .build();
        user.setSubscription(enterprise);
        assertTrue(user.hasActiveSubscription());
        assertTrue(user.hasPremiumSubscription());
    }
}
