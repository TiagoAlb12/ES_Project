package es.backend.unit;

import es.backend.dto.PaymentAuthorizationRequest;
import es.backend.dto.PaymentAuthorizationResponse;
import es.backend.entity.BalanceTransaction;
import es.backend.entity.User;
import es.backend.repositories.BalanceTransactionRepository;
import es.backend.repositories.UserRepository;
import es.backend.service.PaymentGatewayService;
import es.backend.service.impl.BalanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BalanceServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private BalanceTransactionRepository transactionRepository;

    @Mock
    private PaymentGatewayService paymentGatewayService;

    @InjectMocks
    private BalanceService balanceService;

    private User user;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        user = new User();
        user.setId(1L);
        user.setBalance(BigDecimal.valueOf(50));
    }

    // topUpBalance

    // cenario positivo
    @Test
    void topUpBalance_ShouldIncreaseBalanceAndSaveTransaction() {
        PaymentAuthorizationRequest req = new PaymentAuthorizationRequest();
        req.setAmount(BigDecimal.valueOf(25));
        req.setCardNumber("1234567890123456");

        PaymentAuthorizationResponse resp = new PaymentAuthorizationResponse();
        resp.setStatus("AUTHORIZED");
        resp.setTransactionId("TXN123");
        resp.setAuthorizationCode("AUTH999");
        resp.setCardLast4("3456");

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(paymentGatewayService.authorizePayment(req)).thenReturn(resp);
        when(transactionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(userRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        BalanceTransaction tx = balanceService.topUpBalance(1L, req);

        assertEquals(BigDecimal.valueOf(75), user.getBalance());
        assertEquals("TXN123", tx.getTransactionId());
        verify(transactionRepository).save(any(BalanceTransaction.class));
        verify(userRepository).save(user);
    }

    // falha na autorizacao do pagamento
    @Test
    void topUpBalance_ShouldThrowIfPaymentFails() {
        PaymentAuthorizationRequest req = new PaymentAuthorizationRequest();
        req.setAmount(BigDecimal.valueOf(25));

        PaymentAuthorizationResponse resp = new PaymentAuthorizationResponse();
        resp.setStatus("DECLINED");

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(paymentGatewayService.authorizePayment(req)).thenReturn(resp);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> balanceService.topUpBalance(1L, req));

        assertTrue(ex.getMessage().contains("Payment authorization failed"));
    }

    // utilizador nao encontrado
    @Test
    void topUpBalance_ShouldThrowIfUserNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        PaymentAuthorizationRequest req = new PaymentAuthorizationRequest();
        req.setAmount(BigDecimal.valueOf(25));

        assertThrows(RuntimeException.class, () -> balanceService.topUpBalance(1L, req));
    }

    // deductBalance

    // cenario positivo
    @Test
    void deductBalance_ShouldDeductAmountAndSaveTransaction() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(transactionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(userRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        BalanceTransaction tx = balanceService.deductBalance(1L, BigDecimal.valueOf(20), "Parking payment");

        assertEquals(BigDecimal.valueOf(30), user.getBalance());
        assertEquals(BalanceTransaction.TransactionType.PAYMENT, tx.getType());
        verify(transactionRepository).save(any(BalanceTransaction.class));
    }

    // cenarios de erro - valor invalido
    @Test
    void deductBalance_ShouldThrowIfAmountInvalid() {
        assertThrows(IllegalArgumentException.class, () ->
                balanceService.deductBalance(1L, BigDecimal.ZERO, "Invalid")
        );
    }

    // cenarios de erro - utilizador nao encontrado
    @Test
    void deductBalance_ShouldThrowIfUserNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () ->
                balanceService.deductBalance(1L, BigDecimal.valueOf(10), "Payment")
        );
    }

    // cenarios de erro - saldo insuficiente
    @Test
    void deductBalance_ShouldThrowIfInsufficientBalance() {
        user.setBalance(BigDecimal.valueOf(5));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        assertThrows(RuntimeException.class, () ->
                balanceService.deductBalance(1L, BigDecimal.valueOf(10), "Payment")
        );
    }

    // refundBalance

    // cenario positivo - reembolso de saldo
    @Test
    void refundBalance_ShouldIncreaseBalanceAndSaveTransaction() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(transactionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(userRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        BalanceTransaction tx = balanceService.refundBalance(1L, BigDecimal.valueOf(15), "Refund for overpayment");

        assertEquals(BigDecimal.valueOf(65), user.getBalance());
        assertEquals(BalanceTransaction.TransactionType.REFUND, tx.getType());
        verify(transactionRepository).save(any(BalanceTransaction.class));
    }

    // cenarios de erro - utilizador nao encontrado
    @Test
    void refundBalance_ShouldThrowIfUserNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () ->
                balanceService.refundBalance(1L, BigDecimal.TEN, "Refund")
        );
    }

    // getBalance

    // cenario positivo - obter saldo do utilizador
    @Test
    void getBalance_ShouldReturnUserBalance() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        BigDecimal result = balanceService.getBalance(1L);
        assertEquals(BigDecimal.valueOf(50), result);
    }

    // cenarios de erro - utilizador nao encontrado
    @Test
    void getBalance_ShouldThrowIfUserNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> balanceService.getBalance(1L));
    }

    // getTransactionHistory

    // cenario positivo - obter o historico de transacoes com limite
    @Test
    void getTransactionHistory_ShouldReturnTop10IfLimitProvided() {
        List<BalanceTransaction> txs = List.of(new BalanceTransaction(), new BalanceTransaction());
        when(transactionRepository.findTop10ByUserIdOrderByCreatedAtDesc(1L)).thenReturn(txs);

        List<BalanceTransaction> result = balanceService.getTransactionHistory(1L, 10);

        assertEquals(2, result.size());
        verify(transactionRepository).findTop10ByUserIdOrderByCreatedAtDesc(1L);
    }

    // cenario positivo - obter o historico de transacoes sem limite
    @Test
    void getTransactionHistory_ShouldReturnAllIfNoLimit() {
        List<BalanceTransaction> txs = List.of(new BalanceTransaction(), new BalanceTransaction(), new BalanceTransaction());
        when(transactionRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(txs);

        List<BalanceTransaction> result = balanceService.getTransactionHistory(1L, null);

        assertEquals(3, result.size());
        verify(transactionRepository).findByUserIdOrderByCreatedAtDesc(1L);
    }
}
