package es.backend.service.impl;

import es.backend.entity.Payment;
import es.backend.repositories.PaymentRepository;
import es.backend.service.PaymentService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final Tracer tracer;

    public PaymentServiceImpl(PaymentRepository paymentRepository, Tracer tracer) {
        this.paymentRepository = paymentRepository;
        this.tracer = tracer;
    }

    @Override
    public Payment createPayment(Payment payment) {
        Span span = tracer.spanBuilder("PaymentService.createPayment").startSpan();
        try {
            span.setAttribute("payment.amount", payment.getAmount().doubleValue());
            span.setAttribute("payment.zone", payment.getZoneName());
            if (payment.getUser() != null) {
                span.setAttribute("payment.userId", payment.getUser().getId());
                span.setAttribute("payment.userName", payment.getUser().getName());
            }
            Payment saved = paymentRepository.save(payment);
            span.setAttribute("payment.id", saved.getId());
            span.setStatus(StatusCode.OK);
            return saved;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error creating payment");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public List<Payment> getPaymentsByUserId(Long userId) {
        Span span = tracer.spanBuilder("PaymentService.getPaymentsByUserId").startSpan();
        try {
            span.setAttribute("user.id", userId);
            List<Payment> payments = paymentRepository.findByUserIdOrderByTimestampDesc(userId);
            span.setAttribute("payments.count", payments.size());
            span.setStatus(StatusCode.OK);
            return payments;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching user payments");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public List<Payment> getAllPayments() {
        Span span = tracer.spanBuilder("PaymentService.getAllPayments").startSpan();
        try {
            List<Payment> payments = paymentRepository.findAll();
            span.setAttribute("payments.total", payments.size());
            span.setStatus(StatusCode.OK);
            return payments;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching all payments");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<Payment> getPaymentById(Long id) {
        Span span = tracer.spanBuilder("PaymentService.getPaymentById").startSpan();
        try {
            span.setAttribute("payment.id", id);
            Optional<Payment> result = paymentRepository.findById(id);
            span.setStatus(StatusCode.OK);
            return result;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching payment by id");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<Payment> getPaymentByTransactionId(String transactionId) {
        Span span = tracer.spanBuilder("PaymentService.getPaymentByTransactionId").startSpan();
        try {
            span.setAttribute("payment.transactionId", transactionId);
            Optional<Payment> result = paymentRepository.findByTransactionId(transactionId);
            span.setStatus(StatusCode.OK);
            return result;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching payment by transactionId");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public void deletePayment(Long id) {
        Span span = tracer.spanBuilder("PaymentService.deletePayment").startSpan();
        try {
            span.setAttribute("payment.id", id);
            paymentRepository.deleteById(id);
            span.setStatus(StatusCode.OK);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error deleting payment");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Map<String, Object> getRevenueStatistics(String zoneName, String period) {
        Span span = tracer.spanBuilder("PaymentService.getRevenueStatistics").startSpan();
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime startDate;
            switch (period != null ? period.toLowerCase() : "monthly") {
                case "daily":
                    startDate = now.minusDays(1);
                    break;
                case "weekly":
                    startDate = now.minusWeeks(1);
                    break;
                case "monthly":
                    startDate = now.minusMonths(1);
                    break;
                case "all":
                default:
                    startDate = LocalDateTime.of(2020, 1, 1, 0, 0);
                    break;
            }

            List<Payment> payments = (zoneName != null && !zoneName.isEmpty())
                    ? paymentRepository.findByZoneNameAndTimestampBetween(zoneName, startDate, now)
                    : paymentRepository.findByTimestampBetween(startDate, now);

            BigDecimal totalRevenue = payments.stream()
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            long totalTransactions = payments.size();
            BigDecimal averageTransaction = totalTransactions > 0
                    ? totalRevenue.divide(BigDecimal.valueOf(totalTransactions), 2, BigDecimal.ROUND_HALF_UP)
                    : BigDecimal.ZERO;

            Map<String, BigDecimal> revenueByZone = payments.stream()
                    .collect(Collectors.groupingBy(
                            Payment::getZoneName,
                            Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add)
                    ));

            span.setAttribute("zone.name", zoneName);
            span.setAttribute("period", period);
            span.setAttribute("total.revenue", totalRevenue.doubleValue());
            span.setAttribute("total.transactions", totalTransactions);
            span.setStatus(StatusCode.OK);

            Map<String, Object> result = new HashMap<>();
            result.put("totalRevenue", totalRevenue);
            result.put("totalTransactions", totalTransactions);
            result.put("averageTransactionValue", averageTransaction);
            result.put("revenueByZone", revenueByZone);
            result.put("period", period != null ? period : "all");
            result.put("zoneName", zoneName != null ? zoneName : "all");
            result.put("startDate", startDate);
            result.put("endDate", now);

            return result;

        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error generating revenue statistics");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Map<String, Object> getAdminPaymentStatistics(String zoneName, LocalDateTime startDate, LocalDateTime endDate) {
        Span span = tracer.spanBuilder("PaymentService.getAdminPaymentStatistics").startSpan();
        try {
            span.setAttribute("zone.name", zoneName);
            span.setAttribute("start.date", String.valueOf(startDate));
            span.setAttribute("end.date", String.valueOf(endDate));

            List<Payment> payments;
            if (zoneName != null && !zoneName.isEmpty()) {
                payments = (startDate != null && endDate != null)
                        ? paymentRepository.findByZoneNameAndTimestampBetween(zoneName, startDate, endDate)
                        : paymentRepository.findByZoneName(zoneName);
            } else {
                payments = (startDate != null && endDate != null)
                        ? paymentRepository.findByTimestampBetween(startDate, endDate)
                        : paymentRepository.findAll();
            }

            BigDecimal totalRevenue = payments.stream()
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            span.setAttribute("total.revenue", totalRevenue.doubleValue());

            long totalTransactions = payments.size();
            BigDecimal averageTransaction = totalTransactions > 0 ?
                    totalRevenue.divide(BigDecimal.valueOf(totalTransactions), 2, BigDecimal.ROUND_HALF_UP) :
                    BigDecimal.ZERO;

            Map<LocalDate, BigDecimal> revenueByDay = payments.stream()
                    .collect(Collectors.groupingBy(
                            p -> p.getTimestamp().toLocalDate(),
                            Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add)
                    ));

            Map<String, Long> paymentMethodDistribution = payments.stream()
                    .collect(Collectors.groupingBy(
                            Payment::getPaymentMethod,
                            Collectors.counting()
                    ));

            Map<Integer, BigDecimal> revenueByHour = payments.stream()
                    .collect(Collectors.groupingBy(
                            p -> p.getTimestamp().getHour(),
                            Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add)
                    ));

            span.setStatus(StatusCode.OK);
            return Map.of(
                    "totalRevenue", totalRevenue,
                    "totalTransactions", totalTransactions,
                    "averageTransactionValue", averageTransaction,
                    "revenueByDay", revenueByDay,
                    "paymentMethodDistribution", paymentMethodDistribution,
                    "revenueByHour", revenueByHour,
                    "analysisPeriod", Map.of(
                            "startDate", startDate != null ? startDate.toString() : "all",
                            "endDate", endDate != null ? endDate.toString() : "all"
                    )
            );
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error in admin payment statistics");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public BigDecimal getTotalRevenue() {
        Span span = tracer.spanBuilder("PaymentService.getTotalRevenue").startSpan();
        try {
            BigDecimal total = paymentRepository.findAll().stream()
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            span.setAttribute("total.revenue", total.doubleValue());
            span.setStatus(StatusCode.OK);
            return total;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error calculating total revenue");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public BigDecimal getRevenueForZone(String zoneName) {
        Span span = tracer.spanBuilder("PaymentService.getRevenueForZone").startSpan();
        try {
            span.setAttribute("zone.name", zoneName);
            BigDecimal revenue = paymentRepository.findByZoneName(zoneName).stream()
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            span.setAttribute("zone.revenue", revenue.doubleValue());
            span.setStatus(StatusCode.OK);
            return revenue;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error getting revenue for zone");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Map<String, BigDecimal> getRevenueByZone() {
        Span span = tracer.spanBuilder("PaymentService.getRevenueByZone").startSpan();
        try {
            Map<String, BigDecimal> revenueByZone = paymentRepository.findAll().stream()
                    .collect(Collectors.groupingBy(
                            Payment::getZoneName,
                            Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add)
                    ));
            span.setAttribute("zones.count", revenueByZone.size());
            span.setStatus(StatusCode.OK);
            return revenueByZone;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error getting revenue by zone");
            throw e;
        } finally {
            span.end();
        }
    }
}
