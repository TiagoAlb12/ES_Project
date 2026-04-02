package es.backend.repositories;

import es.backend.entity.BalanceTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BalanceTransactionRepository extends JpaRepository<BalanceTransaction, Long> {
    
    List<BalanceTransaction> findByUserIdOrderByCreatedAtDesc(Long userId);
    
    List<BalanceTransaction> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);
}