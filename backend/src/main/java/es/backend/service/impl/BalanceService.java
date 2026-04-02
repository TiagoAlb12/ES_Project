package es.backend.service.impl;

import es.backend.dto.PaymentAuthorizationRequest;
import es.backend.dto.PaymentAuthorizationResponse;
import es.backend.entity.BalanceTransaction;
import es.backend.entity.User;
import es.backend.repositories.BalanceTransactionRepository;
import es.backend.repositories.UserRepository;
import es.backend.service.PaymentGatewayService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class BalanceService {

    private final UserRepository userRepository;
    private final BalanceTransactionRepository transactionRepository;
    private final PaymentGatewayService paymentGatewayService;

    public BalanceService(UserRepository userRepository,
                         BalanceTransactionRepository transactionRepository,
                         PaymentGatewayService paymentGatewayService) {
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.paymentGatewayService = paymentGatewayService;
    }

 
    @Transactional
    public BalanceTransaction topUpBalance(Long userId, PaymentAuthorizationRequest request) {
        log.info("Processing top-up for user {} - Amount: {}", userId, request.getAmount());
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));

        PaymentAuthorizationResponse authResponse = paymentGatewayService.authorizePayment(request);
        
        if (!"AUTHORIZED".equals(authResponse.getStatus())) {
            throw new RuntimeException("Payment authorization failed: " + authResponse.getStatus());
        }

        BigDecimal newBalance = user.getBalance().add(request.getAmount());
        user.setBalance(newBalance);
        userRepository.save(user);

        String cardLast4 = request.getCardNumber() != null 
            ? request.getCardNumber().substring(request.getCardNumber().length() - 4)
            : authResponse.getCardLast4();

        BalanceTransaction transaction = BalanceTransaction.builder()
            .userId(userId)
            .amount(request.getAmount())
            .type(BalanceTransaction.TransactionType.TOP_UP)
            .description("Balance top-up")
            .transactionId(authResponse.getTransactionId())
            .authorizationCode(authResponse.getAuthorizationCode())
            .cardLast4(cardLast4)
            .build();

        BalanceTransaction savedTransaction = transactionRepository.save(transaction);
        
        log.info("Top-up completed. User {} new balance: {}", userId, newBalance);
        
        return savedTransaction;
    }

   
    @Transactional
    public BalanceTransaction deductBalance(Long userId, BigDecimal amount, String description) {
        log.info("Deducting {} from user {} balance", amount, userId);
        
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.getBalance().compareTo(amount) < 0) {
            throw new RuntimeException("Insufficient balance. Current balance: " + user.getBalance() + ", Required: " + amount);
        }

        BigDecimal newBalance = user.getBalance().subtract(amount);
        user.setBalance(newBalance);
        userRepository.save(user);

        BalanceTransaction transaction = BalanceTransaction.builder()
            .userId(userId)
            .amount(amount.negate()) 
            .type(BalanceTransaction.TransactionType.PAYMENT)
            .description(description != null ? description : "Parking payment")
            .transactionId(generateTransactionId())
            .authorizationCode(generateAuthorizationCode())
            .build();

        BalanceTransaction saved = transactionRepository.save(transaction);
        
        log.info("Deduction successful. User {} new balance: {}. Transaction ID: {}", 
                 userId, newBalance, saved.getTransactionId());

        return saved;
    }


    @Transactional
    public BalanceTransaction refundBalance(Long userId, BigDecimal amount, String description) {
        log.info("Refunding {} to user {}", amount, userId);
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));

        BigDecimal newBalance = user.getBalance().add(amount);
        user.setBalance(newBalance);
        userRepository.save(user);

        BalanceTransaction transaction = BalanceTransaction.builder()
            .userId(userId)
            .amount(amount)
            .type(BalanceTransaction.TransactionType.REFUND)
            .description(description != null ? description : "Refund")
            .transactionId(generateTransactionId())
            .authorizationCode(generateAuthorizationCode())
            .build();

        return transactionRepository.save(transaction);
    }

  
    public BigDecimal getBalance(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));
        return user.getBalance() != null ? user.getBalance() : BigDecimal.ZERO;
    }

  
    public List<BalanceTransaction> getTransactionHistory(Long userId, Integer limit) {
        if (limit != null && limit > 0) {
            return transactionRepository.findTop10ByUserIdOrderByCreatedAtDesc(userId);
        }
        return transactionRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

  
    private String generateTransactionId() {
        return "TXN-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

   
    private String generateAuthorizationCode() {
        return "AUTH-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase().replace("-", "");
    }
}