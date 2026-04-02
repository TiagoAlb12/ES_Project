package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.PaymentController;
import es.backend.entity.Payment;
import es.backend.entity.User;
import es.backend.service.FeatureFlagService;
import es.backend.service.PaymentService;
import es.backend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentController.class)
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class PaymentControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentService paymentService;

    @MockBean
    private UserService userService;

    @MockBean
    private FeatureFlagService featureFlagService;

    @Autowired
    private ObjectMapper objectMapper;

    private Payment payment;
    private User user;
    private String userEmail;

    @BeforeEach
    void setup() {
        userEmail = "admin@example.com";
        
        user = User.builder()
                .id(1L)
                .name("testuser")
                .email(userEmail)
                .build();

        payment = createTestPayment(1L, "TXN-001", new BigDecimal("50.00"));
        payment.setUser(user);
    }

    // Helper method for creating test payments
    private Payment createTestPayment(Long id, String transactionId, BigDecimal amount) {
        LocalDateTime now = LocalDateTime.now();
        return Payment.builder()
                .id(id)
                .transactionId(transactionId)
                .licensePlate("AA-00-AA")
                .zoneName("Test Zone")
                .zoneLocation("Test Location")
                .entryTime(now.minusHours(2))
                .exitTime(now)
                .timestamp(now)
                .duration("2 hours")
                .hourlyRate(new BigDecimal("25.00"))
                .amount(amount)
                .paymentMethod("CARD")
                .authorizationCode("AUTH-123")
                .build();
    }

    // Helper method for admin JWT with email
    private org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor adminJwtWithEmail() {
        return jwt().jwt(jwt -> jwt
                .claim("email", userEmail)
                .claim("preferred_username", "testuser"));
    }

    // Tests for endpoints that DON'T require feature flags
    @Test
    void shouldCreatePaymentSuccessfully() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(paymentService.createPayment(any(Payment.class))).thenReturn(payment);

        Payment createRequest = createTestPayment(null, "TXN-NEW", new BigDecimal("50.00"));

        mockMvc.perform(post("/payments")
                        .with(csrf())
                        .with(adminJwtWithEmail())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(50.00))
                .andExpect(jsonPath("$.paymentMethod").value("CARD"))
                .andExpect(jsonPath("$.transactionId").value("TXN-001"));
    }

    @Test
    void shouldGetMyPaymentsSuccessfully() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(paymentService.getPaymentsByUserId(1L)).thenReturn(List.of(payment));

        mockMvc.perform(get("/payments")
                        .with(adminJwtWithEmail()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].transactionId").value("TXN-001"));
    }

    @Test
    void shouldGetPaymentByIdWhenOwner() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(paymentService.getPaymentById(1L)).thenReturn(Optional.of(payment));

        mockMvc.perform(get("/payments/{id}", 1L)
                        .with(adminJwtWithEmail()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentMethod").value("CARD"))
                .andExpect(jsonPath("$.transactionId").value("TXN-001"));
    }

    @Test
    void shouldReturn404WhenPaymentNotFound() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(paymentService.getPaymentById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/payments/{id}", 99L)
                        .with(adminJwtWithEmail()))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn403WhenAccessingOthersPayment() throws Exception {
        User otherUser = User.builder().id(2L).name("other").build();
        Payment otherPayment = createTestPayment(1L, "TXN-OTHER", new BigDecimal("50.00"));
        otherPayment.setUser(otherUser);

        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(paymentService.getPaymentById(1L)).thenReturn(Optional.of(otherPayment));

        mockMvc.perform(get("/payments/{id}", 1L)
                        .with(adminJwtWithEmail()))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldDeletePaymentWhenOwner() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(paymentService.getPaymentById(1L)).thenReturn(Optional.of(payment));
        doNothing().when(paymentService).deletePayment(1L);

        mockMvc.perform(delete("/payments/{id}", 1L)
                        .with(csrf())
                        .with(adminJwtWithEmail()))
                .andExpect(status().isNoContent());

        verify(paymentService).deletePayment(1L);
    }

    @Test
    void shouldReturn404WhenDeletingNonexistentPayment() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(paymentService.getPaymentById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/payments/{id}", 99L)
                        .with(csrf())
                        .with(adminJwtWithEmail()))
                .andExpect(status().isNotFound());

        verify(paymentService, never()).deletePayment(any());
    }

    @Test
    void shouldReturn403WhenDeletingOthersPayment() throws Exception {
        User otherUser = User.builder().id(2L).name("other").build();
        Payment otherPayment = createTestPayment(1L, "TXN-OTHER", new BigDecimal("50.00"));
        otherPayment.setUser(otherUser);

        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(paymentService.getPaymentById(1L)).thenReturn(Optional.of(otherPayment));

        mockMvc.perform(delete("/payments/{id}", 1L)
                        .with(csrf())
                        .with(adminJwtWithEmail()))
                .andExpect(status().isForbidden());

        verify(paymentService, never()).deletePayment(any());
    }

    @Test
    void shouldCreateUnregisteredPaymentSuccessfully() throws Exception {
        Payment request = createTestPayment(null, "TXN-UNREG", new BigDecimal("15.00"));
        request.setUser(null);

        when(paymentService.createPayment(any(Payment.class))).thenReturn(request);

        mockMvc.perform(post("/payments/unregistered")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("TXN-UNREG"))
                .andExpect(jsonPath("$.amount").value(15.00));
    }

    @Test
    void shouldReturnBadRequestWhenUnregisteredPaymentIsInvalid() throws Exception {
        Payment invalidPayment = new Payment(); // missing fields

        mockMvc.perform(post("/payments/unregistered")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidPayment)))
                .andExpect(status().isBadRequest());
    }
}