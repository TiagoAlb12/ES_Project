package es.backend.dto;

import lombok.Data;

@Data
public class SubscriptionRequest {
    private String tier;
    private String paymentMethodId;
    private Double amount;
}