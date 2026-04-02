package es.backend.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaymentAuthorizationResponse {
    private String transactionId;
    private String status;
    private BigDecimal amount;
    private String currency;
    private String cardLast4;
    private String authorizationCode;
    private LocalDateTime timestamp;
    private LocalDateTime expiresAt;
}