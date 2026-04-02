package es.backend.controller;

import es.backend.dto.*;
import es.backend.service.PaymentGatewayService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("payment")
@Slf4j
public class PaymentGatewayController {

    private final PaymentGatewayService paymentGatewayService;

    public PaymentGatewayController(PaymentGatewayService paymentGatewayService) {
        this.paymentGatewayService = paymentGatewayService;
    }

    @PostMapping("/authorize")
    public ResponseEntity<PaymentAuthorizationResponse> authorizePayment(
            @RequestBody PaymentAuthorizationRequest request) {
        
        log.info("Received payment authorization request for license plate: {}", request.getLicensePlate());
        
        try {
            PaymentAuthorizationResponse response = paymentGatewayService.authorizePayment(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Payment authorization failed", e);
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/capture/{transactionId}")
    public ResponseEntity<PaymentCaptureResponse> capturePayment(
            @PathVariable String transactionId,
            @RequestBody PaymentCaptureRequest request) {
        
        log.info("Received payment capture request for transaction: {}", transactionId);
        
        try {
            PaymentCaptureResponse response = paymentGatewayService.capturePayment(transactionId, request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Payment capture failed", e);
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/refund/{transactionId}")
    public ResponseEntity<PaymentCaptureResponse> refundPayment(
            @PathVariable String transactionId,
            @RequestBody PaymentCaptureRequest request) {
        
        log.info("Received payment refund request for transaction: {}", transactionId);
        
        try {
            PaymentCaptureResponse response = paymentGatewayService.refundPayment(transactionId, request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Payment refund failed", e);
            return ResponseEntity.badRequest().build();
        }
    }
}