package es.backend.controller;

import es.backend.entity.Payment;
import es.backend.entity.User;
import es.backend.service.PaymentService;
import es.backend.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Tag(name = "Payment", description = "Payment management API")
@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final UserService userService;

    public PaymentController(PaymentService paymentService, UserService userService) {
        this.paymentService = paymentService;
        this.userService = userService;
    }

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(PaymentController.class);

    @Operation(summary = "Create a new payment", responses = {
            @ApiResponse(responseCode = "200", description = "Payment created successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @PostMapping
    public ResponseEntity<Payment> createPayment(
            @RequestBody Payment payment,
            @AuthenticationPrincipal Jwt jwt) {
        
        User currentUser = userService.syncUserFromKeycloak(jwt);
        payment.setUser(currentUser);
        
        System.out.println("💳 Creating payment for user: " + currentUser.getId() + 
                          " | Amount: €" + payment.getAmount());
        
        Payment created = paymentService.createPayment(payment);
        return ResponseEntity.ok(created);
    }

    @Operation(summary = "Get all payments for current user", responses = {
            @ApiResponse(responseCode = "200", description = "List of user's payments retrieved"),
            @ApiResponse(responseCode = "401", description = "Unauthorized")
    })
    @GetMapping
    public ResponseEntity<List<Payment>> getMyPayments(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String zoneName) {
        User currentUser = userService.syncUserFromKeycloak(jwt);
        List<Payment> payments = paymentService.getPaymentsByUserId(currentUser.getId());
    
        if (zoneName != null && !zoneName.isEmpty()) {
            payments = payments.stream()
                    .filter(p -> zoneName.equalsIgnoreCase(p.getZoneName()))
                    .collect(Collectors.toList());
        }
    
        System.out.println("🔍 Fetching payments for user: " + currentUser.getId() +
                " | Zone filter: " + zoneName + " | Found: " + payments.size());
    
        return ResponseEntity.ok(payments);
    }

    @Operation(summary = "Get all payments with optional zone and period filter", responses = {
        @ApiResponse(responseCode = "200", description = "All payments retrieved"),
        @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<Payment>> getAllPayments(
            @RequestParam(required = false) String zoneName,
            @RequestParam(required = false) String period,
            @AuthenticationPrincipal Jwt jwt) {
        
        String userEmail = jwt.getClaimAsString("email");
        
        List<Payment> allPayments = paymentService.getAllPayments();
        
        if (zoneName != null && !zoneName.isEmpty()) {
            allPayments = allPayments.stream()
                    .filter(payment -> zoneName.equals(payment.getZoneName()))
                    .collect(Collectors.toList());
        }
        
        if (period != null && !period.isEmpty()) {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime startDate;
            
            switch (period.toLowerCase()) {
                case "daily":
                    startDate = now.minusDays(1);
                    break;
                case "weekly":
                    startDate = now.minusWeeks(1);
                    break;
                case "monthly":
                    startDate = now.minusMonths(1);
                    break;
                default:
                    startDate = null;
            }
            
            if (startDate != null) {
                LocalDateTime finalStartDate = startDate;
                allPayments = allPayments.stream()
                        .filter(payment -> payment.getTimestamp().isAfter(finalStartDate))
                        .collect(Collectors.toList());
            }
        }
        
        return ResponseEntity.ok(allPayments);
    }

    @Operation(summary = "Get payment by ID", responses = {
            @ApiResponse(responseCode = "200", description = "Payment found"),
            @ApiResponse(responseCode = "404", description = "Payment not found"),
            @ApiResponse(responseCode = "403", description = "Forbidden - not owner")
    })
    @Parameter(description = "ID of the payment to retrieve")
    @GetMapping("/{id}")
    public ResponseEntity<Payment> getPaymentById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        
        User currentUser = userService.syncUserFromKeycloak(jwt);
        Optional<Payment> paymentOpt = paymentService.getPaymentById(id);
        
        if (paymentOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        Payment payment = paymentOpt.get();
        
        if (!payment.getUser().getId().equals(currentUser.getId())) {
            return ResponseEntity.status(403).build();
        }
        
        return ResponseEntity.ok(payment);
    }

    @Operation(summary = "Delete a payment", responses = {
            @ApiResponse(responseCode = "204", description = "Payment deleted successfully"),
            @ApiResponse(responseCode = "404", description = "Payment not found"),
            @ApiResponse(responseCode = "403", description = "Forbidden - not owner")
    })
    @Parameter(description = "ID of the payment to delete")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePayment(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        
        User currentUser = userService.syncUserFromKeycloak(jwt);
        Optional<Payment> paymentOpt = paymentService.getPaymentById(id);
        
        if (paymentOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        Payment payment = paymentOpt.get();
        
        if (!payment.getUser().getId().equals(currentUser.getId())) {
            return ResponseEntity.status(403).build();
        }
        
        paymentService.deletePayment(id);
        
        System.out.println("🗑️ Payment deleted: " + id + " by user: " + currentUser.getId());
        
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get revenue statistics by zone", responses = {
        @ApiResponse(responseCode = "200", description = "Revenue statistics retrieved"),
        @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    @GetMapping("/revenue/by-zone")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getRevenueByZone(
            @RequestParam(required = false) String zoneName,
            @RequestParam(required = false) String period, 
            @AuthenticationPrincipal Jwt jwt) {
        
        String userEmail = jwt.getClaimAsString("email");

        Map<String, Object> revenueStats = paymentService.getRevenueStatistics(zoneName, period);
        return ResponseEntity.ok(revenueStats);
    }

    @Operation(summary = "Get payment statistics for admin", responses = {
            @ApiResponse(responseCode = "200", description = "Payment statistics retrieved"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    @GetMapping("/admin/statistics")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getPaymentStatistics(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String zoneName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        
        Map<String, Object> stats = paymentService.getAdminPaymentStatistics(zoneName, startDate, endDate);
        return ResponseEntity.ok(stats);
    }

    @Operation(summary = "Get total revenue", responses = {
            @ApiResponse(responseCode = "200", description = "Total revenue retrieved"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    @GetMapping("/revenue/total")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getTotalRevenue(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");

        return ResponseEntity.ok(Map.of(
            "totalRevenue", paymentService.getTotalRevenue(),
            "currency", "EUR"
        ));
    }

    @Operation(summary = "Get revenue by zone", responses = {
            @ApiResponse(responseCode = "200", description = "Revenue by zone retrieved"),
            @ApiResponse(responseCode = "403", description = "Forbidden")
    })
    @GetMapping("/revenue/by-zones")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getRevenueByZones(@AuthenticationPrincipal Jwt jwt) {
        String userEmail = jwt.getClaimAsString("email");

        return ResponseEntity.ok(Map.of(
            "revenueByZone", paymentService.getRevenueByZone(),
            "currency", "EUR"
        ));
    }

    @Operation(summary = "Create payment for unregistered user", responses = {
        @ApiResponse(responseCode = "200", description = "Payment created successfully"),
        @ApiResponse(responseCode = "400", description = "Invalid payment data")
    })
    @PostMapping("/unregistered")
    public ResponseEntity<Payment> createUnregisteredPayment(@RequestBody Payment payment) {
        
        System.out.println("💳 Creating payment for unregistered user: " + 
                        " | Amount: €" + payment.getAmount() + 
                        " | Plate: " + payment.getLicensePlate());
        
        payment.setUser(null); 
        
        if (payment.getTransactionId() == null || payment.getLicensePlate() == null || 
            payment.getZoneName() == null || payment.getAmount() == null) {
            return ResponseEntity.badRequest().build();
        }
        
        Payment created = paymentService.createPayment(payment);
        return ResponseEntity.ok(created);
    }
}