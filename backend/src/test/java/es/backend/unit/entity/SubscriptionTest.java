package es.backend.unit.entity;

import es.backend.entity.Subscription;
import es.backend.entity.User;
import es.backend.enums.SubscriptionPlan;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class SubscriptionTest {

    @Test
    void shouldCreateSubscriptionAndAccessFields() {
        User user = new User();
        user.setId(1L);
        user.setName("Alice");

        LocalDateTime start = LocalDateTime.of(2025, 10, 1, 0, 0);
        LocalDateTime end = start.plusMonths(1);

        Subscription sub = new Subscription();
        sub.setId(100L);
        sub.setUser(user);
        sub.setPlan(SubscriptionPlan.BASIC);
        sub.setStartDate(start);
        sub.setEndDate(end);
        sub.setIsActive(true);
        sub.setPrice(9.99);
        sub.setDurationDays(30);

        assertAll("Subscription basic fields",
                () -> assertEquals(100L, sub.getId()),
                () -> assertEquals(user, sub.getUser()),
                () -> assertEquals(SubscriptionPlan.BASIC, sub.getPlan()),
                () -> assertEquals(start, sub.getStartDate()),
                () -> assertEquals(end, sub.getEndDate()),
                () -> assertTrue(sub.getIsActive()),
                () -> assertEquals(9.99, sub.getPrice()),
                () -> assertEquals(30, sub.getDurationDays())
        );
    }

    @Test
    void shouldBuildSubscriptionWithDefaultInactive() {
        User user = User.builder().id(2L).name("Bob").build();

        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusMonths(6);

        Subscription sub = Subscription.builder()
                .id(200L)
                .user(user)
                .plan(SubscriptionPlan.PREMIUM)
                .startDate(start)
                .endDate(end)
                .price(49.99)
                .durationDays(180)
                .build();

        assertAll("Subscription built via builder",
                () -> assertEquals(200L, sub.getId()),
                () -> assertEquals(user, sub.getUser()),
                () -> assertEquals(SubscriptionPlan.PREMIUM, sub.getPlan()),
                () -> assertEquals(start, sub.getStartDate()),
                () -> assertEquals(end, sub.getEndDate()),
                () -> assertFalse(sub.getIsActive(), "Por padrão deve ser false"),
                () -> assertEquals(49.99, sub.getPrice()),
                () -> assertEquals(180, sub.getDurationDays())
        );

        String str = sub.toString();
        assertTrue(str.contains("PREMIUM"));
        assertTrue(str.contains("id=200"));
    }

    @Test
    void shouldTestEqualsAndHashCode() {
        Subscription s1 = Subscription.builder().id(1L).plan(SubscriptionPlan.BASIC).build();
        Subscription s2 = Subscription.builder().id(1L).plan(SubscriptionPlan.BASIC).build();
        Subscription s3 = Subscription.builder().id(2L).plan(SubscriptionPlan.ENTERPRISE).build();

        assertAll("Equals and hashCode",
                () -> assertEquals(s1, s2),
                () -> assertEquals(s1.hashCode(), s2.hashCode()),
                () -> assertNotEquals(s1, s3),
                () -> assertNotEquals(s1.hashCode(), s3.hashCode())
        );
    }

    @Test
    void shouldCreateSubscriptionUsingAllArgsConstructor() {
        User user = User.builder().id(3L).name("Charlie").build();
        LocalDateTime start = LocalDateTime.of(2025, 10, 1, 8, 0);
        LocalDateTime end = start.plusMonths(12);

        Subscription sub = new Subscription(
                300L,
                user,
                SubscriptionPlan.ENTERPRISE,
                start,
                end,
                true,
                99.99,
                365
        );

        assertAll("AllArgsConstructor",
                () -> assertEquals(300L, sub.getId()),
                () -> assertEquals(user, sub.getUser()),
                () -> assertEquals(SubscriptionPlan.ENTERPRISE, sub.getPlan()),
                () -> assertEquals(start, sub.getStartDate()),
                () -> assertEquals(end, sub.getEndDate()),
                () -> assertTrue(sub.getIsActive()),
                () -> assertEquals(99.99, sub.getPrice()),
                () -> assertEquals(365, sub.getDurationDays())
        );
    }

    @Test
    void shouldHandleNoArgsConstructorAndNulls() {
        Subscription sub = new Subscription();

        assertAll("NoArgsConstructor and default values",
                () -> assertNull(sub.getUser()),
                () -> assertNull(sub.getPlan()),
                () -> assertNull(sub.getStartDate()),
                () -> assertFalse(sub.getIsActive(), "O valor padrão deve ser false mesmo no construtor vazio")
        );

        sub.setPlan(SubscriptionPlan.BASIC);
        assertEquals(SubscriptionPlan.BASIC, sub.getPlan());
    }
}
