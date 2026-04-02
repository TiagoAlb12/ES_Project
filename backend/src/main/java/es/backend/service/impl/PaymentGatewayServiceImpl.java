package es.backend.service.impl;

import es.backend.dto.*;
import es.backend.service.PaymentGatewayService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
@Slf4j
public class PaymentGatewayServiceImpl implements PaymentGatewayService {

    private final RestTemplate restTemplate;
    private final Tracer tracer;

    @Value("${payment.gateway.url:http://wiremock:8080}")
    private String paymentGatewayUrl;

    public PaymentGatewayServiceImpl(RestTemplate restTemplate, Tracer tracer) {
        this.restTemplate = restTemplate;
        this.tracer = tracer;
    }

    @Override
    public PaymentAuthorizationResponse authorizePayment(PaymentAuthorizationRequest request) {
        Span span = tracer.spanBuilder("PaymentGatewayService.authorizePayment").startSpan();
        try {
            span.setAttribute("payment.license_plate", request.getLicensePlate());
            span.setAttribute("payment.amount", request.getAmount().toPlainString());
            span.setAttribute("gateway.endpoint", paymentGatewayUrl + "/api/v1/payments/authorize");

            log.info("Authorizing payment for license plate: {}", request.getLicensePlate());

            String url = paymentGatewayUrl + "/api/v1/payments/authorize";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<PaymentAuthorizationRequest> entity = new HttpEntity<>(request, headers);

            ResponseEntity<PaymentAuthorizationResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    PaymentAuthorizationResponse.class
            );

            PaymentAuthorizationResponse body = response.getBody();
            if (body != null) {
                span.setAttribute("gateway.status", "success");
                span.setAttribute("gateway.transaction_id", body.getTransactionId());
            }

            log.info("Payment authorized successfully: {}", body != null ? body.getTransactionId() : "N/A");
            return body;

        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error authorizing payment");
            log.error("Error authorizing payment", e);
            throw new RuntimeException("Payment authorization failed: " + e.getMessage());
        } finally {
            span.end();
        }
    }

    @Override
    public PaymentCaptureResponse capturePayment(String transactionId, PaymentCaptureRequest request) {
        Span span = tracer.spanBuilder("PaymentGatewayService.capturePayment").startSpan();
        try {
            span.setAttribute("gateway.transaction_id", transactionId);
            span.setAttribute("gateway.endpoint", paymentGatewayUrl + "/api/v1/payments/capture");

            log.info("Capturing payment for transaction: {}", transactionId);

            String url = paymentGatewayUrl + "/api/v1/payments/capture/" + transactionId;

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<PaymentCaptureRequest> entity = new HttpEntity<>(request, headers);

            ResponseEntity<PaymentCaptureResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    PaymentCaptureResponse.class
            );

            span.setAttribute("gateway.status", "captured");
            log.info("Payment captured successfully: {}", transactionId);
            return response.getBody();

        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error capturing payment");
            log.error("Error capturing payment", e);
            throw new RuntimeException("Payment capture failed: " + e.getMessage());
        } finally {
            span.end();
        }
    }

    @Override
    public PaymentCaptureResponse refundPayment(String transactionId, PaymentCaptureRequest request) {
        Span span = tracer.spanBuilder("PaymentGatewayService.refundPayment").startSpan();
        try {
            span.setAttribute("gateway.transaction_id", transactionId);
            span.setAttribute("gateway.endpoint", paymentGatewayUrl + "/api/v1/payments/refund");

            log.info("Refunding payment for transaction: {}", transactionId);

            String url = paymentGatewayUrl + "/api/v1/payments/refund/" + transactionId;

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<PaymentCaptureRequest> entity = new HttpEntity<>(request, headers);

            ResponseEntity<PaymentCaptureResponse> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    PaymentCaptureResponse.class
            );

            span.setAttribute("gateway.status", "refunded");
            log.info("Payment refunded successfully: {}", transactionId);
            return response.getBody();

        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error refunding payment");
            log.error("Error refunding payment", e);
            throw new RuntimeException("Payment refund failed: " + e.getMessage());
        } finally {
            span.end();
        }
    }
}
