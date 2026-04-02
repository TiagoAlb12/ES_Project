package es.backend.service;

import es.backend.entity.Payment;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface PaymentService {
    Payment createPayment(Payment payment);
    List<Payment> getPaymentsByUserId(Long userId);
    List<Payment> getAllPayments();
    Optional<Payment> getPaymentById(Long id);
    Optional<Payment> getPaymentByTransactionId(String transactionId);
    void deletePayment(Long id);
    
    Map<String, Object> getRevenueStatistics(String zoneName, String period);
    Map<String, Object> getAdminPaymentStatistics(String zoneName, LocalDateTime startDate, LocalDateTime endDate);
    BigDecimal getTotalRevenue();
    BigDecimal getRevenueForZone(String zoneName);
    Map<String, BigDecimal> getRevenueByZone();
}