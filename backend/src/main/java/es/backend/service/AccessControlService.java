package es.backend.service;

import es.backend.entity.AccessControl;
import java.util.List;
import java.util.Optional;

public interface AccessControlService {
    AccessControl createAccessControl(AccessControl accessControl);
    Optional<AccessControl> getAccessControlById(Long id);
    Optional<AccessControl> getLastAccessByVehicle(Long vehicleId);
    List<AccessControl> getAllAccessControls();
    List<AccessControl> getAccessControlsByVehicle(Long vehicleId);
    AccessControl updateAccessControl(Long id, AccessControl accessControl);
    void deleteAccessControl(Long id);
}
