package es.backend.repositories;

import es.backend.entity.ParkingEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface ParkingEntryRepository extends JpaRepository<ParkingEntry, Long> {
    
    Optional<ParkingEntry> findByLicensePlateAndStatus(
        String licensePlate, 
        ParkingEntry.EntryStatus status
    );
    
    // ✨ NOVO MÉTODO
    Optional<ParkingEntry> findByLicensePlateAndStatusAndCardLast4(
        String licensePlate, 
        ParkingEntry.EntryStatus status,
        String cardLast4
    );
    
    Optional<ParkingEntry> findByTransactionId(String transactionId);
}