package es.backend.unit;

import es.backend.dto.*;
import es.backend.entity.ParkingEntry;
import es.backend.repositories.ParkingEntryRepository;
import es.backend.service.GateLogService;
import es.backend.service.PaymentGatewayService;
import es.backend.service.impl.ParkingServiceImpl;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.SpanBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ParkingServiceImplTest {

    @Mock
    private ParkingEntryRepository parkingEntryRepository;

    @Mock
    private PaymentGatewayService paymentGatewayService;

    @Mock
    private GateLogService gateLogService;

    @Mock
    private Tracer tracer;

    @Mock
    private Span span;

    @Mock
    private SpanBuilder spanBuilder;

    @InjectMocks
    private ParkingServiceImpl parkingService;

    private PaymentAuthorizationRequest request;
    private PaymentAuthorizationResponse authResponse;
    private ParkingEntry entry;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        when(tracer.spanBuilder(anyString())).thenReturn(spanBuilder);
        when(spanBuilder.startSpan()).thenReturn(span);

        when(span.setAttribute(anyString(), any())).thenReturn(span);
        when(span.setStatus(any(), anyString())).thenReturn(span);
        when(span.recordException(any())).thenReturn(span);

        doNothing().when(span).end();

        request = new PaymentAuthorizationRequest();
        request.setLicensePlate("AA-11-BB");
        request.setParkingZoneId("1");
        request.setAmount(BigDecimal.valueOf(10));
        request.setCardNumber("1234567812345678");

        authResponse = new PaymentAuthorizationResponse();
        authResponse.setTransactionId("TXN123");
        authResponse.setAuthorizationCode("AUTH456");
        authResponse.setCardLast4("5678");

        entry = new ParkingEntry();
        entry.setId(1L);
        entry.setLicensePlate("AA11BB");
        entry.setParkingZoneId(1L);
        entry.setEntryTime(LocalDateTime.now().minusHours(1));
        entry.setStatus(ParkingEntry.EntryStatus.ACTIVE);
        entry.setHoldAmount(BigDecimal.TEN);
        entry.setTransactionId("TXN123");
    }

    // create entry

    @Test
    void createEntry_ShouldSaveNewEntry() {
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.empty());

        when(parkingEntryRepository.save(any())).thenAnswer(i -> {
            ParkingEntry e = i.getArgument(0);
            if (e.getId() == null) e.setId(1L);
            return e;
        });

        ParkingEntry result = parkingService.createEntry(request, authResponse);

        assertEquals("AA11BB", result.getLicensePlate());
        assertEquals(ParkingEntry.EntryStatus.ACTIVE, result.getStatus());
        assertEquals("5678", result.getCardLast4());
        verify(parkingEntryRepository).save(any(ParkingEntry.class));
    }

    @Test
    void createEntry_ShouldThrowIfVehicleAlreadyActive() {
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.of(new ParkingEntry()));

        assertThrows(RuntimeException.class,
                () -> parkingService.createEntry(request, authResponse));
    }

    @Test
    void createEntry_ShouldUseCardNumberIfAuthResponseCardLast4IsNull() {
        authResponse.setCardLast4(null);
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.empty());

        when(parkingEntryRepository.save(any())).thenAnswer(i -> {
            ParkingEntry e = i.getArgument(0);
            if (e.getId() == null) e.setId(1L);
            return e;
        });

        ParkingEntry result = parkingService.createEntry(request, authResponse);

        assertEquals("5678", result.getCardLast4());
    }

    // process exit

    @Test
    void processExit_ShouldCapturePaymentAndComplete() {
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.of(entry));

        PaymentCaptureResponse captureResponse = new PaymentCaptureResponse();
        captureResponse.setTransactionId("CAPTURE123");

        when(paymentGatewayService.capturePayment(anyString(), any()))
                .thenReturn(captureResponse);

        when(parkingEntryRepository.save(any())).thenAnswer(i -> {
            ParkingEntry e = i.getArgument(0);
            if (e.getId() == null) e.setId(1L);
            return e;
        });

        ParkingEntry result = parkingService.processExit("AA-11-BB", 1L);

        assertEquals(ParkingEntry.EntryStatus.COMPLETED, result.getStatus());
        assertNotNull(result.getExitTime());
        verify(paymentGatewayService).capturePayment(anyString(), any());
        verify(parkingEntryRepository).save(any(ParkingEntry.class));
    }

    @Test
    void processExit_ShouldThrowIfNoActiveSessionFound() {
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> parkingService.processExit("AA-11-BB", 1L));
    }

    @Test
    void processExit_ShouldThrowIfZoneMismatch() {
        entry.setParkingZoneId(99L);
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.of(entry));

        assertThrows(RuntimeException.class,
                () -> parkingService.processExit("AA-11-BB", 1L));
    }

    @Test
    void processExit_ShouldHandlePaymentCaptureFailure() {
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.of(entry));
        when(paymentGatewayService.capturePayment(anyString(), any()))
                .thenThrow(new RuntimeException("Gateway error"));

        assertThrows(RuntimeException.class,
                () -> parkingService.processExit("AA-11-BB", 1L));
    }

    // get active entry

    @Test
    void getActiveEntry_ShouldReturnEntry() {
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.of(entry));

        ParkingEntry result = parkingService.getActiveEntry("AA-11-BB");

        assertEquals(entry, result);
        verify(parkingEntryRepository).findByLicensePlateAndStatus("AA11BB", ParkingEntry.EntryStatus.ACTIVE);
    }

    @Test
    void getActiveEntry_ShouldThrowIfNotFound() {
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> parkingService.getActiveEntry("AA-11-BB"));
    }

    // calculateParkingFee

    @Test
    void calculateParkingFee_ShouldCalculateMinimumFee() {
        ParkingEntry shortStay = new ParkingEntry();
        shortStay.setEntryTime(LocalDateTime.now().minusMinutes(5));
        shortStay.setExitTime(LocalDateTime.now());
        shortStay.setHoldAmount(BigDecimal.TEN);

        BigDecimal result = parkingService.calculateParkingFee(shortStay, BigDecimal.valueOf(2.50));
        assertEquals(BigDecimal.valueOf(0.50).setScale(2), result);
    }

    @Test
    void calculateParkingFee_ShouldCapAtHoldAmount() {
        entry.setExitTime(LocalDateTime.now().plusHours(10));
        BigDecimal result = parkingService.calculateParkingFee(entry, BigDecimal.valueOf(10));
        assertEquals(0, result.compareTo(entry.getHoldAmount()));
    }

    // get active entry by plate and card

    @Test
    void getActiveEntryByPlateAndCard_ShouldReturnEntry() {
        when(parkingEntryRepository.findByLicensePlateAndStatusAndCardLast4(anyString(), any(), anyString()))
                .thenReturn(Optional.of(entry));

        ParkingEntry result = parkingService.getActiveEntryByPlateAndCard("AA11BB", "5678");

        assertEquals(entry, result);
        verify(parkingEntryRepository)
                .findByLicensePlateAndStatusAndCardLast4("AA11BB", ParkingEntry.EntryStatus.ACTIVE, "5678");
    }

    @Test
    void getActiveEntryByPlateAndCard_ShouldThrowIfNotFound() {
        when(parkingEntryRepository.findByLicensePlateAndStatusAndCardLast4(anyString(), any(), anyString()))
                .thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> parkingService.getActiveEntryByPlateAndCard("AA11BB", "9999"));
    }

    @Test
    void calculateParkingFee_ShouldCalculateProportionalFee() {
        ParkingEntry e = new ParkingEntry();
        e.setEntryTime(LocalDateTime.now().minusHours(2));
        e.setExitTime(LocalDateTime.now());
        e.setHoldAmount(BigDecimal.valueOf(20));

        BigDecimal fee = parkingService.calculateParkingFee(e, BigDecimal.valueOf(3)); // 3€/hora
        assertTrue(fee.compareTo(BigDecimal.ZERO) > 0);
        assertTrue(fee.compareTo(e.getHoldAmount()) < 0);
    }

    @Test
    void createEntry_ShouldHandleEmptyAuthResponseGracefully() {
        PaymentAuthorizationResponse emptyAuth = new PaymentAuthorizationResponse(); // sem campos
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenReturn(Optional.empty());

        when(parkingEntryRepository.save(any())).thenAnswer(i -> {
            ParkingEntry e = i.getArgument(0);
            if (e.getId() == null) e.setId(1L);
            return e;
        });

        ParkingEntry result = parkingService.createEntry(request, emptyAuth);

        assertNotNull(result);
        assertEquals(ParkingEntry.EntryStatus.ACTIVE, result.getStatus());
    }

    @Test
    void processExit_ShouldAlwaysEndSpanOnException() {
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenThrow(new RuntimeException("DB failure"));

        assertThrows(RuntimeException.class, () -> parkingService.processExit("AA-11-BB", 1L));

        verify(span).end();
    }

    @Test
    void createEntry_ShouldEndSpanOnException() {
        when(parkingEntryRepository.findByLicensePlateAndStatus(anyString(), any()))
                .thenThrow(new RuntimeException("DB error"));

        assertThrows(RuntimeException.class, () -> parkingService.createEntry(request, authResponse));

        verify(span).recordException(any());
        verify(span).end();
    }

    @Test
    void getActiveEntryByPlateAndCard_ShouldNormalizePlate() {
        when(parkingEntryRepository.findByLicensePlateAndStatusAndCardLast4(anyString(), any(), anyString()))
                .thenReturn(Optional.of(entry));

        ParkingEntry result = parkingService.getActiveEntryByPlateAndCard("AA-11-BB", "5678");

        assertEquals(entry, result);
        verify(parkingEntryRepository)
                .findByLicensePlateAndStatusAndCardLast4("AA-11-BB", ParkingEntry.EntryStatus.ACTIVE, "5678");
    }

}
