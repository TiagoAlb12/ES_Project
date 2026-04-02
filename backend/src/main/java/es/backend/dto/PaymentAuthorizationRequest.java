package es.backend.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaymentAuthorizationRequest {
    private BigDecimal amount;
    private String currency;
    private String cardNumber;
    private String cardHolderName;
    private String expiryDate;
    private String cvv;
    private String licensePlate;
    private String parkingZoneId;
}