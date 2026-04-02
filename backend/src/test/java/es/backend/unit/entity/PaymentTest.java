package es.backend.unit.entity;

import es.backend.entity.Payment;
import es.backend.entity.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class PaymentTest {

    @Test
    void shouldCreatePaymentAndAccessFields() {
        User user = new User();
        user.setId(1L);
        user.setName("Alice");

        LocalDateTime now = LocalDateTime.now();
        Payment payment = new Payment();
        payment.setId(100L);
        payment.setTransactionId("TXN-001");
        payment.setAmount(new BigDecimal("25.50"));
        payment.setPaymentMethod("CARD");
        payment.setUser(user);
        payment.setLicensePlate("AA-00-AA");
        payment.setZoneName("Downtown");
        payment.setZoneLocation("Main Street");
        payment.setEntryTime(now.minusHours(2));
        payment.setExitTime(now);
        payment.setTimestamp(now);
        payment.setDuration("2 hours");
        payment.setHourlyRate(new BigDecimal("12.75"));
        payment.setAuthorizationCode("AUTH-123");

        assertAll("Payment fields",
                () -> assertEquals(100L, payment.getId()),
                () -> assertEquals("TXN-001", payment.getTransactionId()),
                () -> assertEquals(new BigDecimal("25.50"), payment.getAmount()),
                () -> assertEquals("CARD", payment.getPaymentMethod()),
                () -> assertEquals(user, payment.getUser()),
                () -> assertEquals("Alice", payment.getUser().getName()),
                () -> assertEquals("AA-00-AA", payment.getLicensePlate()),
                () -> assertEquals("Downtown", payment.getZoneName()),
                () -> assertEquals("Main Street", payment.getZoneLocation()),
                () -> assertEquals("2 hours", payment.getDuration()),
                () -> assertEquals(new BigDecimal("12.75"), payment.getHourlyRate()),
                () -> assertEquals("AUTH-123", payment.getAuthorizationCode())
        );
    }

    @Test
    void shouldBuildPaymentWithBuilder() {
        User user = User.builder()
                .id(2L)
                .name("Bob")
                .build();

        LocalDateTime now = LocalDateTime.now();
        Payment payment = Payment.builder()
                .id(200L)
                .transactionId("TXN-002")
                .amount(new BigDecimal("99.99"))
                .paymentMethod("PAYPAL")
                .user(user)
                .licensePlate("BB-11-BB")
                .zoneName("Airport")
                .zoneLocation("Terminal A")
                .entryTime(now.minusHours(3))
                .exitTime(now)
                .timestamp(now)
                .duration("3 hours")
                .hourlyRate(new BigDecimal("33.33"))
                .authorizationCode("AUTH-456")
                .build();

        assertAll("Builder and fields",
                () -> assertEquals(200L, payment.getId()),
                () -> assertEquals("TXN-002", payment.getTransactionId()),
                () -> assertEquals(new BigDecimal("99.99"), payment.getAmount()),
                () -> assertEquals("PAYPAL", payment.getPaymentMethod()),
                () -> assertEquals(user, payment.getUser()),
                () -> assertEquals("BB-11-BB", payment.getLicensePlate()),
                () -> assertEquals("Airport", payment.getZoneName()),
                () -> assertEquals("Terminal A", payment.getZoneLocation()),
                () -> assertEquals("3 hours", payment.getDuration()),
                () -> assertEquals(new BigDecimal("33.33"), payment.getHourlyRate())
        );
    }

    @Test
    void shouldTestEqualsAndHashCode() {
        LocalDateTime now = LocalDateTime.now();

        Payment p1 = Payment.builder()
                .id(1L).transactionId("TXN-A")
                .amount(new BigDecimal("10.00")).paymentMethod("CARD")
                .licensePlate("CC-22-CC").zoneName("Zone1")
                .entryTime(now.minusHours(1)).exitTime(now).timestamp(now)
                .hourlyRate(new BigDecimal("10.00")).build();

        Payment p2 = Payment.builder()
                .id(1L).transactionId("TXN-A")
                .amount(new BigDecimal("10.00")).paymentMethod("CARD")
                .licensePlate("CC-22-CC").zoneName("Zone1")
                .entryTime(now.minusHours(1)).exitTime(now).timestamp(now)
                .hourlyRate(new BigDecimal("10.00")).build();

        Payment p3 = Payment.builder()
                .id(2L).transactionId("TXN-B")
                .amount(new BigDecimal("20.00")).paymentMethod("MBWAY")
                .licensePlate("DD-33-DD").zoneName("Zone2")
                .entryTime(now.minusHours(2)).exitTime(now).timestamp(now)
                .hourlyRate(new BigDecimal("10.00")).build();

        assertAll("Equals and hashCode",
                () -> assertEquals(p1, p2),
                () -> assertEquals(p1.hashCode(), p2.hashCode()),
                () -> assertNotEquals(p1, p3),
                () -> assertNotEquals(p1.hashCode(), p3.hashCode())
        );
    }

    @Test
    void shouldTestToStringContainsKeyInfo() {
        LocalDateTime now = LocalDateTime.now();

        Payment payment = Payment.builder()
                .id(5L).transactionId("TXN-005")
                .amount(new BigDecimal("123.45"))
                .paymentMethod("MBWAY")
                .licensePlate("EE-44-EE")
                .zoneName("Shopping Mall")
                .entryTime(now.minusHours(4)).exitTime(now).timestamp(now)
                .hourlyRate(new BigDecimal("30.86"))
                .build();

        String result = payment.toString();
        assertAll("toString validation",
                () -> assertTrue(result.contains("MBWAY")),
                () -> assertTrue(result.contains("123.45")),
                () -> assertTrue(result.contains("TXN-005")),
                () -> assertTrue(result.contains("Shopping Mall"))
        );
    }

    @Test
    void shouldCreatePaymentUsingAllArgsConstructor() {
        User user = User.builder().id(3L).name("Charlie").build();
        LocalDateTime now = LocalDateTime.now();

        Payment payment = new Payment(
                300L,
                "TXN-003",
                user,
                "FF-55-FF",
                "University",
                "Campus North",
                now.minusHours(5),
                now,
                now,
                "5 hours",
                new BigDecimal("15.00"),
                new BigDecimal("75.00"),
                "BANK_TRANSFER",
                "AUTH-789"
        );

        assertAll("AllArgsConstructor",
                () -> assertEquals(300L, payment.getId()),
                () -> assertEquals("TXN-003", payment.getTransactionId()),
                () -> assertEquals(user, payment.getUser()),
                () -> assertEquals("FF-55-FF", payment.getLicensePlate()),
                () -> assertEquals("University", payment.getZoneName()),
                () -> assertEquals("Campus North", payment.getZoneLocation()),
                () -> assertEquals("5 hours", payment.getDuration()),
                () -> assertEquals(new BigDecimal("15.00"), payment.getHourlyRate()),
                () -> assertEquals(new BigDecimal("75.00"), payment.getAmount()),
                () -> assertEquals("BANK_TRANSFER", payment.getPaymentMethod()),
                () -> assertEquals("AUTH-789", payment.getAuthorizationCode())
        );
    }

    @Test
    void shouldHandleOptionalFields() {
        LocalDateTime now = LocalDateTime.now();

        Payment payment = Payment.builder()
                .id(400L)
                .transactionId("TXN-004")
                .user(User.builder().id(4L).name("Diana").build())
                .licensePlate("GG-66-GG")
                .zoneName("Hospital")
                .entryTime(now.minusHours(1))
                .exitTime(now)
                .timestamp(now)
                .duration("1 hour")
                .hourlyRate(new BigDecimal("20.00"))
                .amount(new BigDecimal("20.00"))
                .paymentMethod("CASH")
                .build();

        assertAll("Optional fields",
                () -> assertNull(payment.getZoneLocation()),
                () -> assertNull(payment.getAuthorizationCode()),
                () -> assertEquals("CASH", payment.getPaymentMethod())
        );
    }

    @Test
    void shouldCreateEmptyPaymentWithNoArgsConstructor() {
        Payment empty = new Payment();
        assertNull(empty.getTransactionId());
        assertNull(empty.getUser());
        assertNull(empty.getPaymentMethod());
    }

    @Test
    void shouldHandleNullUserGracefullyInToStringAndEquals() {
        Payment p1 = Payment.builder().id(1L).transactionId("TXN-NULL").build();
        Payment p2 = Payment.builder().id(1L).transactionId("TXN-NULL").build();

        assertDoesNotThrow(() -> p1.toString());
        assertEquals(p1, p2);
    }
}
