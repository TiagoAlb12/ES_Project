package es.backend.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaymentCaptureResponse {
    private String transactionId;
    private String refundId;
    private String status;
    private BigDecimal amount;
    private String currency;
    private LocalDateTime capturedAt;
    private LocalDateTime refundedAt;
    private BigDecimal fee;
    private BigDecimal net;
    private String reason;
}