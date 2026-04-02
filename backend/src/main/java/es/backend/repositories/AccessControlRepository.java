package es.backend.repositories;

import es.backend.entity.AccessControl;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AccessControlRepository extends JpaRepository<AccessControl, Long> {
    List<AccessControl> findByVehicleId(Long vehicleId);
    List<AccessControl> findByVehicleIdOrderByTimestampDesc(Long vehicleId);
}
