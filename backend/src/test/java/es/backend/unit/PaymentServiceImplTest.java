package es.backend.unit;

import es.backend.entity.Payment;
import es.backend.entity.User;
import es.backend.repositories.PaymentRepository;
import es.backend.service.impl.PaymentServiceImpl;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.Tracer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepository;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    @Mock
    private Tracer tracer;

    @Mock
    private Span span;

    @Mock
    private SpanBuilder spanBuilder;


    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        when(tracer.spanBuilder(anyString())).thenReturn(spanBuilder);
        when(spanBuilder.startSpan()).thenReturn(span);
        when(span.setAttribute(anyString(), any())).thenReturn(span);
        when(span.setStatus(any(), anyString())).thenReturn(span);
        when(span.recordException(any())).thenReturn(span);
        doNothing().when(span).end();

        paymentService = new PaymentServiceImpl(paymentRepository, tracer);
    }

    @Test
    void createPayment_ShouldSavePayment() {
        Payment payment = createTestPayment(1L, "TXN-001", new BigDecimal("20.00"));

        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        Payment result = paymentService.createPayment(payment);

        assertEquals(new BigDecimal("20.00"), result.getAmount());
        assertEquals("CARD", result.getPaymentMethod());
        verify(paymentRepository).save(payment);
    }

    @Test
    void getPaymentById_ShouldReturnIfExists() {
        Payment payment = createTestPayment(1L, "TXN-001", new BigDecimal("20.00"));

        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        Optional<Payment> result = paymentService.getPaymentById(1L);

        assertTrue(result.isPresent());
        assertEquals(1L, result.get().getId());
        assertEquals("TXN-001", result.get().getTransactionId());
    }

    @Test
    void getPaymentById_ShouldReturnEmptyIfNotFound() {
        when(paymentRepository.findById(99L)).thenReturn(Optional.empty());

        Optional<Payment> result = paymentService.getPaymentById(99L);

        assertTrue(result.isEmpty());
    }

    @Test
    void getAllPayments_ShouldReturnList() {
        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("20.00"));
        Payment p2 = createTestPayment(2L, "TXN-002", new BigDecimal("30.00"));

        when(paymentRepository.findAll()).thenReturn(List.of(p1, p2));

        List<Payment> result = paymentService.getAllPayments();

        assertEquals(2, result.size());
        verify(paymentRepository).findAll();
    }

    @Test
    void deletePayment_ShouldCallRepositoryDelete() {
        doNothing().when(paymentRepository).deleteById(1L);

        paymentService.deletePayment(1L);

        verify(paymentRepository).deleteById(1L);
    }

    @Test
    void getPaymentsByUserId_ShouldReturnPaymentsForUser() {
        User user1 = User.builder().id(1L).name("User 1").build();
        User user2 = User.builder().id(2L).name("User 2").build();

        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("20.00"));
        p1.setUser(user1);
        
        Payment p2 = createTestPayment(2L, "TXN-002", new BigDecimal("30.00"));
        p2.setUser(user2);

        when(paymentRepository.findByUserIdOrderByTimestampDesc(1L)).thenReturn(List.of(p1));

        List<Payment> result = paymentService.getPaymentsByUserId(1L);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getUser().getId());
        verify(paymentRepository).findByUserIdOrderByTimestampDesc(1L);
    }

    @Test
    void getPaymentsByUserId_ShouldReturnEmptyListIfNoMatch() {
        when(paymentRepository.findByUserIdOrderByTimestampDesc(99L)).thenReturn(List.of());

        List<Payment> result = paymentService.getPaymentsByUserId(99L);

        assertTrue(result.isEmpty());
        verify(paymentRepository).findByUserIdOrderByTimestampDesc(99L);
    }

    @Test
    void getPaymentByTransactionId_ShouldReturnPayment() {
        Payment payment = createTestPayment(1L, "TXN-001", new BigDecimal("20.00"));

        when(paymentRepository.findByTransactionId("TXN-001")).thenReturn(Optional.of(payment));

        Optional<Payment> result = paymentService.getPaymentByTransactionId("TXN-001");

        assertTrue(result.isPresent());
        assertEquals("TXN-001", result.get().getTransactionId());
        verify(paymentRepository).findByTransactionId("TXN-001");
    }

    @Test
    void getPaymentByTransactionId_ShouldReturnEmptyIfNotFound() {
        when(paymentRepository.findByTransactionId("NONEXISTENT")).thenReturn(Optional.empty());

        Optional<Payment> result = paymentService.getPaymentByTransactionId("NONEXISTENT");

        assertTrue(result.isEmpty());
    }

    // Helper method to create test payments
    private Payment createTestPayment(Long id, String transactionId, BigDecimal amount) {
        LocalDateTime now = LocalDateTime.now();
        User user = User.builder().id(1L).name("Test User").build();

        return Payment.builder()
                .id(id)
                .transactionId(transactionId)
                .user(user)
                .licensePlate("AA-00-AA")
                .zoneName("Test Zone")
                .zoneLocation("Test Location")
                .entryTime(now.minusHours(2))
                .exitTime(now)
                .timestamp(now)
                .duration("2 hours")
                .hourlyRate(new BigDecimal("10.00"))
                .amount(amount)
                .paymentMethod("CARD")
                .authorizationCode("AUTH-123")
                .build();
    }

    @Test
    void getRevenueStatistics_ShouldHandleDailyPeriod() {
        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("10.00"));
        Payment p2 = createTestPayment(2L, "TXN-002", new BigDecimal("20.00"));

        when(paymentRepository.findByTimestampBetween(any(), any()))
                .thenReturn(List.of(p1, p2));

        var result = paymentService.getRevenueStatistics(null, "daily");

        assertEquals(new BigDecimal("30.00"), result.get("totalRevenue"));
        assertEquals(2L, result.get("totalTransactions"));
        assertNotNull(result.get("averageTransactionValue"));
        verify(paymentRepository).findByTimestampBetween(any(), any());
    }

    @Test
    void getRevenueStatistics_ShouldHandleZoneFilter() {
        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("50.00"));
        when(paymentRepository.findByZoneNameAndTimestampBetween(eq("ZoneA"), any(), any()))
                .thenReturn(List.of(p1));

        var result = paymentService.getRevenueStatistics("ZoneA", "weekly");

        assertEquals(new BigDecimal("50.00"), result.get("totalRevenue"));
        verify(paymentRepository).findByZoneNameAndTimestampBetween(eq("ZoneA"), any(), any());
    }

    @Test
    void getRevenueStatistics_ShouldDefaultToAllWhenPeriodUnknown() {
        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("15.00"));
        when(paymentRepository.findByTimestampBetween(any(), any()))
                .thenReturn(List.of(p1));

        var result = paymentService.getRevenueStatistics(null, "unknown");

        assertEquals(new BigDecimal("15.00"), result.get("totalRevenue"));
        verify(paymentRepository).findByTimestampBetween(any(), any());
    }

    @Test
    void getAdminPaymentStatistics_ShouldHandleZoneAndDateRange() {
        LocalDateTime start = LocalDateTime.now().minusDays(3);
        LocalDateTime end = LocalDateTime.now();
        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("10.00"));
        Payment p2 = createTestPayment(2L, "TXN-002", new BigDecimal("20.00"));

        when(paymentRepository.findByZoneNameAndTimestampBetween(eq("ZoneA"), any(), any()))
                .thenReturn(List.of(p1, p2));

        var result = paymentService.getAdminPaymentStatistics("ZoneA", start, end);

        assertEquals(new BigDecimal("30.00"), result.get("totalRevenue"));
        verify(paymentRepository).findByZoneNameAndTimestampBetween(eq("ZoneA"), any(), any());
    }

    @Test
    void getAdminPaymentStatistics_ShouldHandleNoZoneAndNoDates() {
        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("10.00"));
        when(paymentRepository.findAll()).thenReturn(List.of(p1));

        var result = paymentService.getAdminPaymentStatistics(null, null, null);

        assertEquals(new BigDecimal("10.00"), result.get("totalRevenue"));
        verify(paymentRepository).findAll();
    }

    @Test
    void getTotalRevenue_ShouldSumAllPayments() {
        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("5.00"));
        Payment p2 = createTestPayment(2L, "TXN-002", new BigDecimal("10.00"));
        when(paymentRepository.findAll()).thenReturn(List.of(p1, p2));

        BigDecimal result = paymentService.getTotalRevenue();

        assertEquals(new BigDecimal("15.00"), result);
        verify(paymentRepository).findAll();
    }

    @Test
    void getRevenueForZone_ShouldSumPaymentsForZone() {
        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("25.00"));
        when(paymentRepository.findByZoneName("ZoneA")).thenReturn(List.of(p1));

        BigDecimal result = paymentService.getRevenueForZone("ZoneA");

        assertEquals(new BigDecimal("25.00"), result);
        verify(paymentRepository).findByZoneName("ZoneA");
    }

    @Test
    void getRevenueByZone_ShouldGroupPaymentsByZone() {
        Payment p1 = createTestPayment(1L, "TXN-001", new BigDecimal("10.00"));
        p1.setZoneName("ZoneA");
        Payment p2 = createTestPayment(2L, "TXN-002", new BigDecimal("20.00"));
        p2.setZoneName("ZoneB");
        when(paymentRepository.findAll()).thenReturn(List.of(p1, p2));

        var result = paymentService.getRevenueByZone();

        assertEquals(2, result.size());
        assertTrue(result.containsKey("ZoneA"));
        assertTrue(result.containsKey("ZoneB"));
        verify(paymentRepository).findAll();
    }
}