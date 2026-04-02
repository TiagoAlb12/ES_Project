package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.BalanceController;
import es.backend.dto.PaymentAuthorizationRequest;
import es.backend.entity.BalanceTransaction;
import es.backend.entity.User;
import es.backend.service.UserService;
import es.backend.service.impl.BalanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BalanceController.class)
@AutoConfigureMockMvc  // ✅ agora os filtros de segurança estão ativos
class BalanceControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BalanceService balanceService;

    @MockBean
    private UserService userService;

    @Autowired
    private ObjectMapper objectMapper;

    private Jwt jwt;
    private User user;

    @BeforeEach
    void setup() {
        jwt = Jwt.withTokenValue("fake-jwt")
                .header("alg", "none")
                .claim("sub", "user-123")
                .claim("preferred_username", "alice")
                .build();

        user = User.builder()
                .id(1L)
                .name("Alice")
                .build();
    }

    @Test
    void shouldGetBalanceSuccessfully() throws Exception {
        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(user);
        when(balanceService.getBalance(1L)).thenReturn(new BigDecimal("50.00"));

        mockMvc.perform(get("/balance").with(jwt().jwt(jwt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(50.00))
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.currency").value("EUR"));
    }

    @Test
    void shouldTopUpBalanceSuccessfully() throws Exception {
        BalanceTransaction transaction = BalanceTransaction.builder()
                .transactionId("TXN123")
                .authorizationCode("AUTH456")
                .amount(new BigDecimal("25.00"))
                .cardLast4("1234")
                .build();

        BalanceController.TopUpRequest request = new BalanceController.TopUpRequest();
        request.setAmount(new BigDecimal("25.00"));
        request.setCardNumber("1234567812341234");
        request.setCardHolderName("Alice");
        request.setExpiryDate("12/25");
        request.setCvv("123");

        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(user);
        when(balanceService.topUpBalance(eq(1L), any(PaymentAuthorizationRequest.class))).thenReturn(transaction);
        when(balanceService.getBalance(1L)).thenReturn(new BigDecimal("75.00"));

        mockMvc.perform(post("/balance/top-up")
                        .with(jwt().jwt(jwt))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.transactionId").value("TXN123"))
                .andExpect(jsonPath("$.authorizationCode").value("AUTH456"))
                .andExpect(jsonPath("$.newBalance").value(75.00));
    }

    @Test
    void shouldHandleTopUpFailureGracefully() throws Exception {
        BalanceController.TopUpRequest request = new BalanceController.TopUpRequest();
        request.setAmount(new BigDecimal("30.00"));

        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(user);
        doThrow(new RuntimeException("Payment failed")).when(balanceService)
                .topUpBalance(eq(1L), any(PaymentAuthorizationRequest.class));

        mockMvc.perform(post("/balance/top-up")
                        .with(jwt().jwt(jwt))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("Payment failed"));
    }

    @Test
    void shouldDebitBalanceSuccessfully() throws Exception {
        BalanceController.DebitRequest request = new BalanceController.DebitRequest();
        request.setAmount(new BigDecimal("10.00"));
        request.setDescription("Parking payment");
        request.setReference("REF-1");

        BalanceTransaction transaction = BalanceTransaction.builder()
                .transactionId("TXN789")
                .description("Parking payment")
                .createdAt(LocalDateTime.now())
                .build();

        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(user);
        when(balanceService.getBalance(1L)).thenReturn(new BigDecimal("50.00"), new BigDecimal("40.00"));
        when(balanceService.deductBalance(eq(1L), any(), any())).thenReturn(transaction);

        mockMvc.perform(post("/balance/debit")
                        .with(jwt().jwt(jwt))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.transactionId").value("TXN789"))
                .andExpect(jsonPath("$.newBalance").value(40.00))
                .andExpect(jsonPath("$.description").value("Parking payment"));
    }

    @Test
    void shouldReturnBadRequestWhenInsufficientFunds() throws Exception {
        BalanceController.DebitRequest request = new BalanceController.DebitRequest();
        request.setAmount(new BigDecimal("100.00"));

        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(user);
        when(balanceService.getBalance(1L)).thenReturn(new BigDecimal("50.00"));

        mockMvc.perform(post("/balance/debit")
                        .with(jwt().jwt(jwt))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("Insufficient funds"))
                .andExpect(jsonPath("$.currentBalance").value(50.00))
                .andExpect(jsonPath("$.requiredAmount").value(100.00));
    }

    @Test
    void shouldHandleDebitExceptionGracefully() throws Exception {
        BalanceController.DebitRequest request = new BalanceController.DebitRequest();
        request.setAmount(new BigDecimal("10.00"));

        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(user);
        when(balanceService.getBalance(1L)).thenReturn(new BigDecimal("20.00"));
        doThrow(new RuntimeException("Unexpected error")).when(balanceService)
                .deductBalance(eq(1L), any(), any());

        mockMvc.perform(post("/balance/debit")
                        .with(jwt().jwt(jwt))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("Unexpected error"));
    }

    @Test
    void shouldReturnTransactionHistorySuccessfully() throws Exception {
        BalanceTransaction t1 = BalanceTransaction.builder().id(1L).amount(new BigDecimal("10.00")).build();
        BalanceTransaction t2 = BalanceTransaction.builder().id(2L).amount(new BigDecimal("15.00")).build();

        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(user);
        when(balanceService.getTransactionHistory(1L, null)).thenReturn(List.of(t1, t2));

        mockMvc.perform(get("/balance/transactions").with(jwt().jwt(jwt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void shouldReturnTransactionHistoryWithLimit() throws Exception {
        BalanceTransaction t = BalanceTransaction.builder().id(3L).amount(new BigDecimal("20.00")).build();

        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(user);
        when(balanceService.getTransactionHistory(1L, 5)).thenReturn(List.of(t));

        mockMvc.perform(get("/balance/transactions")
                        .param("limit", "5")
                        .with(jwt().jwt(jwt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}
