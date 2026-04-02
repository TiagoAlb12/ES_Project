package es.backend.unit.entity;

import es.backend.entity.BalanceTransaction;
import es.backend.entity.BalanceTransaction.TransactionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class BalanceTransactionTest {

    @Test
    void shouldCreateTransactionUsingBuilder() {
        LocalDateTime now = LocalDateTime.of(2025, 10, 29, 12, 0);

        BalanceTransaction tx = BalanceTransaction.builder()
                .id(1L)
                .userId(42L)
                .amount(BigDecimal.valueOf(25.50))
                .type(TransactionType.TOP_UP)
                .description("User top-up")
                .transactionId("TX123")
                .authorizationCode("AUTH456")
                .cardLast4("1234")
                .createdAt(now)
                .build();

        assertAll("BalanceTransaction fields",
                () -> assertEquals(1L, tx.getId()),
                () -> assertEquals(42L, tx.getUserId()),
                () -> assertEquals(BigDecimal.valueOf(25.50), tx.getAmount()),
                () -> assertEquals(TransactionType.TOP_UP, tx.getType()),
                () -> assertEquals("User top-up", tx.getDescription()),
                () -> assertEquals("TX123", tx.getTransactionId()),
                () -> assertEquals("AUTH456", tx.getAuthorizationCode()),
                () -> assertEquals("1234", tx.getCardLast4()),
                () -> assertEquals(now, tx.getCreatedAt())
        );

        String str = tx.toString();
        assertTrue(str.contains("TOP_UP"), "toString deve conter o tipo da transação");
        assertTrue(str.contains("25.5"), "toString deve conter o montante");
    }

    @Test
    void shouldSetCreatedAtAutomaticallyOnPersist() throws Exception {
        BalanceTransaction tx = new BalanceTransaction();
        assertNull(tx.getCreatedAt(), "Antes do persist, createdAt deve ser null");

        var method = BalanceTransaction.class.getDeclaredMethod("onCreate");
        method.setAccessible(true);
        method.invoke(tx);

        assertNotNull(tx.getCreatedAt(), "Após onCreate, createdAt deve ser definido");
        assertTrue(tx.getCreatedAt().isBefore(LocalDateTime.now().plusSeconds(1)));
    }

    @Test
    void shouldCompareEqualityAndHashCode() {
        BalanceTransaction t1 = BalanceTransaction.builder().id(1L).userId(42L).build();
        BalanceTransaction t2 = BalanceTransaction.builder().id(1L).userId(42L).build();
        BalanceTransaction t3 = BalanceTransaction.builder().id(2L).userId(99L).build();

        assertEquals(t1, t2, "Objetos com o mesmo id devem ser iguais");
        assertNotEquals(t1, t3, "Objetos com ids diferentes não devem ser iguais");
        assertEquals(t1.hashCode(), t2.hashCode(), "hashCode deve ser igual para objetos iguais");
        assertNotEquals(t1.hashCode(), t3.hashCode(), "hashCode deve ser diferente para objetos distintos");
    }

    @Test
    void shouldContainAllTransactionTypes() {
        TransactionType[] values = TransactionType.values();

        assertEquals(3, values.length, "Deve haver 3 tipos de transação definidos");
        assertArrayEquals(
                new TransactionType[]{TransactionType.TOP_UP, TransactionType.PAYMENT, TransactionType.REFUND},
                values
        );
    }
}
