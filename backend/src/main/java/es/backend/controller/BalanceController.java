package es.backend.controller;

import es.backend.dto.PaymentAuthorizationRequest;
import es.backend.entity.BalanceTransaction;
import es.backend.entity.User;
import es.backend.service.UserService;
import es.backend.service.impl.BalanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "Balance", description = "User balance and wallet management API")
@RestController
@RequestMapping("/balance")
@Slf4j
public class BalanceController {

    private final BalanceService balanceService;
    private final UserService userService;

    public BalanceController(BalanceService balanceService, UserService userService) {
        this.balanceService = balanceService;
        this.userService = userService;
    }

    @Operation(summary = "Get current user balance", responses = {
            @ApiResponse(responseCode = "200", description = "Balance retrieved successfully"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @GetMapping
    public ResponseEntity<Map<String, Object>> getBalance(@AuthenticationPrincipal Jwt jwt) {
        User user = userService.syncUserFromKeycloak(jwt);
        BigDecimal balance = balanceService.getBalance(user.getId());
        
        Map<String, Object> response = new HashMap<>();
        response.put("balance", balance);
        response.put("userId", user.getId());
        response.put("currency", "EUR");
        
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Top-up balance with credit card", responses = {
            @ApiResponse(responseCode = "200", description = "Top-up successful"),
            @ApiResponse(responseCode = "400", description = "Payment failed")
    })
    @PostMapping("/top-up")
    public ResponseEntity<Map<String, Object>> topUpBalance(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody TopUpRequest request) {
        
        log.info("Received top-up request for amount: {}", request.getAmount());
        
        User user = userService.syncUserFromKeycloak(jwt);
        
        try {
            PaymentAuthorizationRequest paymentRequest = new PaymentAuthorizationRequest();
            paymentRequest.setAmount(request.getAmount());
            paymentRequest.setCurrency("EUR");
            paymentRequest.setCardNumber(request.getCardNumber());
            paymentRequest.setCardHolderName(request.getCardHolderName());
            paymentRequest.setExpiryDate(request.getExpiryDate());
            paymentRequest.setCvv(request.getCvv());
            
            BalanceTransaction transaction = balanceService.topUpBalance(user.getId(), paymentRequest);
            
            BigDecimal newBalance = balanceService.getBalance(user.getId());
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("transactionId", transaction.getTransactionId());
            response.put("authorizationCode", transaction.getAuthorizationCode());
            response.put("amount", transaction.getAmount());
            response.put("newBalance", newBalance);
            response.put("cardLast4", transaction.getCardLast4());
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Top-up failed", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        }
    }

    @Operation(summary = "Debit amount from balance for parking payment", responses = {
            @ApiResponse(responseCode = "200", description = "Debit successful"),
            @ApiResponse(responseCode = "400", description = "Insufficient funds or invalid request")
    })
    @PostMapping("/debit")
    public ResponseEntity<Map<String, Object>> debitBalance(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody DebitRequest request) {
        
        log.info("Received debit request for amount: {} - Description: {}", 
                 request.getAmount(), request.getDescription());
        
        User user = userService.syncUserFromKeycloak(jwt);
        
        try {
            BigDecimal currentBalance = balanceService.getBalance(user.getId());
            
            if (currentBalance.compareTo(request.getAmount()) < 0) {
                log.warn("Insufficient funds for user {}. Required: {}, Available: {}", 
                         user.getId(), request.getAmount(), currentBalance);
                
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("success", false);
                errorResponse.put("error", "Insufficient funds");
                errorResponse.put("currentBalance", currentBalance);
                errorResponse.put("requiredAmount", request.getAmount());
                return ResponseEntity.badRequest().body(errorResponse);
            }
            
            BalanceTransaction transaction = balanceService.deductBalance(
                user.getId(), 
                request.getAmount(),
                request.getDescription() != null ? request.getDescription() : "Parking payment"
            );
            
            BigDecimal newBalance = balanceService.getBalance(user.getId());
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("transactionId", transaction.getTransactionId());
            response.put("amount", request.getAmount());
            response.put("previousBalance", currentBalance);
            response.put("newBalance", newBalance);
            response.put("description", transaction.getDescription());
            response.put("reference", request.getReference());
            response.put("timestamp", transaction.getCreatedAt());
            
            log.info("Debit successful for user {}. New balance: {}", user.getId(), newBalance);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Debit failed for user {}", user.getId(), e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        }
    }

    @Operation(summary = "Get transaction history", responses = {
            @ApiResponse(responseCode = "200", description = "Transaction history retrieved")
    })
    @GetMapping("/transactions")
    public ResponseEntity<List<BalanceTransaction>> getTransactions(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Integer limit) {
        
        User user = userService.syncUserFromKeycloak(jwt);
        List<BalanceTransaction> transactions = balanceService.getTransactionHistory(user.getId(), limit);
        
        return ResponseEntity.ok(transactions);
    }

    public static class TopUpRequest {
        private BigDecimal amount;
        private String cardNumber;
        private String cardHolderName;
        private String expiryDate;
        private String cvv;

        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
        
        public String getCardNumber() { return cardNumber; }
        public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }
        
        public String getCardHolderName() { return cardHolderName; }
        public void setCardHolderName(String cardHolderName) { this.cardHolderName = cardHolderName; }
        
        public String getExpiryDate() { return expiryDate; }
        public void setExpiryDate(String expiryDate) { this.expiryDate = expiryDate; }
        
        public String getCvv() { return cvv; }
        public void setCvv(String cvv) { this.cvv = cvv; }
    }

    public static class DebitRequest {
        private BigDecimal amount;
        private String description;
        private String reference;

        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        
        public String getReference() { return reference; }
        public void setReference(String reference) { this.reference = reference; }
    }
}