package es.backend.repositories;

import es.backend.entity.GateLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GateLogRepository extends JpaRepository<GateLog, Long>, JpaSpecificationExecutor<GateLog> {
    
    List<GateLog> findByParkingZoneIdOrderByTimestampDesc(Long parkingZoneId);
    
    List<GateLog> findByLicensePlateOrderByTimestampDesc(String licensePlate);
}
