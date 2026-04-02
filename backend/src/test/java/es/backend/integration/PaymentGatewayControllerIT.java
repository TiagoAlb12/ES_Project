package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.PaymentGatewayController;
import es.backend.dto.*;
import es.backend.service.PaymentGatewayService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentGatewayController.class)
@AutoConfigureMockMvc(addFilters = false)
class PaymentGatewayControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentGatewayService paymentGatewayService;

    @Autowired
    private ObjectMapper objectMapper;

    private PaymentAuthorizationRequest authRequest;
    private PaymentCaptureRequest captureRequest;
    private PaymentAuthorizationResponse authResponse;
    private PaymentCaptureResponse captureResponse;

    @BeforeEach
    void setup() {
        authRequest = new PaymentAuthorizationRequest();
        authRequest.setLicensePlate("AA-11-BB");
        authRequest.setAmount(new BigDecimal("5.00"));

        captureRequest = new PaymentCaptureRequest();
        authRequest.setAmount(new BigDecimal("5.00"));

        authResponse = new PaymentAuthorizationResponse();
        authResponse.setTransactionId("txn123");
        authResponse.setAuthorizationCode("auth999");

        captureResponse = new PaymentCaptureResponse();
        captureResponse.setTransactionId("txn123");
        captureResponse.setStatus("SUCCESS");
    }

    // /authorize

    @Test
    void shouldAuthorizePaymentSuccessfully() throws Exception {
        when(paymentGatewayService.authorizePayment(any(PaymentAuthorizationRequest.class))).thenReturn(authResponse);

        mockMvc.perform(post("/payment/authorize")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(authRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("txn123"))
                .andExpect(jsonPath("$.authorizationCode").value("auth999"));
    }

    @Test
    void shouldHandleExceptionInAuthorizePayment() throws Exception {
        when(paymentGatewayService.authorizePayment(any(PaymentAuthorizationRequest.class)))
                .thenThrow(new RuntimeException("Payment failed"));

        mockMvc.perform(post("/payment/authorize")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(authRequest)))
                .andExpect(status().isBadRequest());
    }

    // /capture/{transactionId}

    @Test
    void shouldCapturePaymentSuccessfully() throws Exception {
        when(paymentGatewayService.capturePayment(eq("txn123"), any(PaymentCaptureRequest.class)))
                .thenReturn(captureResponse);

        mockMvc.perform(post("/payment/capture/{transactionId}", "txn123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(captureRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("txn123"))
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    void shouldHandleExceptionInCapturePayment() throws Exception {
        when(paymentGatewayService.capturePayment(eq("txn123"), any(PaymentCaptureRequest.class)))
                .thenThrow(new RuntimeException("Capture failed"));

        mockMvc.perform(post("/payment/capture/{transactionId}", "txn123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(captureRequest)))
                .andExpect(status().isBadRequest());
    }

    // /refund/{transactionId}

    @Test
    void shouldRefundPaymentSuccessfully() throws Exception {
        when(paymentGatewayService.refundPayment(eq("txn123"), any(PaymentCaptureRequest.class)))
                .thenReturn(captureResponse);

        mockMvc.perform(post("/payment/refund/{transactionId}", "txn123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(captureRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("txn123"))
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    void shouldHandleExceptionInRefundPayment() throws Exception {
        when(paymentGatewayService.refundPayment(eq("txn123"), any(PaymentCaptureRequest.class)))
                .thenThrow(new RuntimeException("Refund failed"));

        mockMvc.perform(post("/payment/refund/{transactionId}", "txn123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(captureRequest)))
                .andExpect(status().isBadRequest());
    }
}
