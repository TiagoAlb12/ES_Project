package es.backend.service;

import es.backend.dto.*;

public interface PaymentGatewayService {
    PaymentAuthorizationResponse authorizePayment(PaymentAuthorizationRequest request);
    PaymentCaptureResponse capturePayment(String transactionId, PaymentCaptureRequest request);
    PaymentCaptureResponse refundPayment(String transactionId, PaymentCaptureRequest request);
}