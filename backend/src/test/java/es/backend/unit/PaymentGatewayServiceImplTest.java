package es.backend.unit;

import es.backend.dto.*;
import es.backend.service.impl.PaymentGatewayServiceImpl;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.Tracer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PaymentGatewayServiceImplTest {

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private Tracer tracer;

    @Mock
    private Span span;

    @Mock
    private SpanBuilder spanBuilder;

    @InjectMocks
    private PaymentGatewayServiceImpl paymentGatewayService;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        when(tracer.spanBuilder(anyString())).thenReturn(spanBuilder);
        when(spanBuilder.startSpan()).thenReturn(span);
        when(span.setAttribute(anyString(), any())).thenReturn(span);
        when(span.setStatus(any(), anyString())).thenReturn(span);
        when(span.recordException(any())).thenReturn(span);
        doNothing().when(span).end();

        paymentGatewayService = new PaymentGatewayServiceImpl(restTemplate, tracer);

        try {
            java.lang.reflect.Field field = PaymentGatewayServiceImpl.class.getDeclaredField("paymentGatewayUrl");
            field.setAccessible(true);
            field.set(paymentGatewayService, "http://mock-gateway");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void authorizePayment_ShouldReturnResponse_WhenSuccess() {
        PaymentAuthorizationRequest request = new PaymentAuthorizationRequest();
        request.setLicensePlate("AA-11-BB");
        request.setAmount(new BigDecimal("10.00"));

        PaymentAuthorizationResponse expected = new PaymentAuthorizationResponse();
        expected.setTransactionId("TXN-123");

        ResponseEntity<PaymentAuthorizationResponse> mockResponse =
                new ResponseEntity<>(expected, HttpStatus.OK);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(PaymentAuthorizationResponse.class)
        )).thenReturn(mockResponse);

        PaymentAuthorizationResponse result = paymentGatewayService.authorizePayment(request);

        assertEquals("TXN-123", result.getTransactionId());
        verify(restTemplate).exchange(
                contains("/authorize"), eq(HttpMethod.POST), any(HttpEntity.class), eq(PaymentAuthorizationResponse.class)
        );
    }

    @Test
    void authorizePayment_ShouldThrowRuntimeException_WhenRestTemplateFails() {
        PaymentAuthorizationRequest request = new PaymentAuthorizationRequest();
        request.setLicensePlate("AA-11-BB");

        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(PaymentAuthorizationResponse.class)))
                .thenThrow(new RuntimeException("Connection refused"));

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                paymentGatewayService.authorizePayment(request)
        );

        assertTrue(
                ex.getMessage() != null && ex.getMessage().contains("Payment authorization failed"),
                "Expected message to contain 'Payment authorization failed' but got: " + ex.getMessage()
        );
    }

    @Test
    void capturePayment_ShouldReturnResponse_WhenSuccess() {
        PaymentCaptureRequest request = new PaymentCaptureRequest();
        request.setAmount(new java.math.BigDecimal("10.00"));
        request.setReason("Parking");

        PaymentCaptureResponse expected = new PaymentCaptureResponse();
        expected.setTransactionId("CAPTURE-123");

        ResponseEntity<PaymentCaptureResponse> mockResponse =
                new ResponseEntity<>(expected, HttpStatus.OK);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(PaymentCaptureResponse.class)
        )).thenReturn(mockResponse);

        PaymentCaptureResponse result = paymentGatewayService.capturePayment("TXN-123", request);

        assertEquals("CAPTURE-123", result.getTransactionId());
        verify(restTemplate).exchange(contains("/capture/TXN-123"), eq(HttpMethod.POST), any(HttpEntity.class), eq(PaymentCaptureResponse.class));
    }

    @Test
    void capturePayment_ShouldThrowRuntimeException_WhenRestTemplateFails() {
        PaymentCaptureRequest request = new PaymentCaptureRequest();
        request.setAmount(new java.math.BigDecimal("10.00"));

        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(PaymentCaptureResponse.class)))
                .thenThrow(new RuntimeException("Timeout"));

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                paymentGatewayService.capturePayment("TXN-123", request)
        );

        assertTrue(ex.getMessage().contains("Payment capture failed"));
    }

    @Test
    void refundPayment_ShouldReturnResponse_WhenSuccess() {
        PaymentCaptureRequest request = new PaymentCaptureRequest();
        request.setAmount(new java.math.BigDecimal("5.00"));

        PaymentCaptureResponse expected = new PaymentCaptureResponse();
        expected.setTransactionId("REFUND-789");

        ResponseEntity<PaymentCaptureResponse> mockResponse =
                new ResponseEntity<>(expected, HttpStatus.OK);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(PaymentCaptureResponse.class)
        )).thenReturn(mockResponse);

        PaymentCaptureResponse result = paymentGatewayService.refundPayment("TXN-999", request);

        assertEquals("REFUND-789", result.getTransactionId());
        verify(restTemplate).exchange(contains("/refund/TXN-999"), eq(HttpMethod.POST), any(HttpEntity.class), eq(PaymentCaptureResponse.class));
    }

    @Test
    void refundPayment_ShouldThrowRuntimeException_WhenRestTemplateFails() {
        PaymentCaptureRequest request = new PaymentCaptureRequest();
        request.setAmount(new java.math.BigDecimal("5.00"));

        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(PaymentCaptureResponse.class)))
                .thenThrow(new RuntimeException("HTTP 500"));

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                paymentGatewayService.refundPayment("TXN-999", request)
        );

        assertTrue(ex.getMessage().contains("Payment refund failed"));
    }
}
