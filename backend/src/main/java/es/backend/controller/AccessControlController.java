package es.backend.controller;

import es.backend.entity.AccessControl;
import es.backend.entity.Vehicle;
import es.backend.enums.EventType;
import es.backend.service.AccessControlService;
import es.backend.service.UserService;
import es.backend.service.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Tag(name = "AccessControl", description = "Access Control management API")
@RestController
@RequestMapping("/accesscontrol")
public class AccessControlController {

    private final AccessControlService accessControlService;
    private final VehicleService vehicleService;
    private final UserService userService;

    public AccessControlController(AccessControlService accessControlService,
                                   VehicleService vehicleService,
                                   UserService userService) {
        this.accessControlService = accessControlService;
        this.vehicleService = vehicleService;
        this.userService = userService;
    }


    @Operation(summary = "Register a vehicle access event (ENTRY or EXIT)", responses = {
            @ApiResponse(responseCode = "200", description = "AccessControl created successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid event type or access sequence"),
            @ApiResponse(responseCode = "404", description = "Vehicle not found")
    })
    @PostMapping("/vehicle/{vehicleId}")
    public ResponseEntity<Object> createAccessControl(
            @PathVariable Long vehicleId,
            @RequestParam EventType eventType,
            @RequestParam(required = false) Long validatorId) {

        Optional<Vehicle> vehicleOpt = vehicleService.getVehicleById(vehicleId);
        if (vehicleOpt.isEmpty()) {
            return ResponseEntity.status(404).body("Vehicle not found.");
        }

        Vehicle vehicle = vehicleOpt.get();
        Optional<AccessControl> lastRecordOpt = accessControlService.getLastAccessByVehicle(vehicleId);

        if (lastRecordOpt.isPresent()) {
            AccessControl lastRecord = lastRecordOpt.get();

            if (lastRecord.getEventType() == EventType.ENTRY && eventType == EventType.ENTRY) {
                return ResponseEntity.badRequest()
                        .body("Invalid operation: vehicle already inside (cannot ENTRY again).");
            }
            if (lastRecord.getEventType() == EventType.EXIT && eventType == EventType.EXIT) {
                return ResponseEntity.badRequest()
                        .body("Invalid operation: vehicle already outside (cannot EXIT again).");
            }
        } else if (eventType == EventType.EXIT) {
            return ResponseEntity.badRequest()
                    .body("Invalid operation: cannot EXIT without a prior ENTRY record.");
        }

        AccessControl.AccessControlBuilder builder = AccessControl.builder()
                .vehicle(vehicle)
                .eventType(eventType)
                .timestamp(LocalDateTime.now());

        if (validatorId != null) {
            userService.getUserById(validatorId).ifPresent(builder::validatedBy);
        }

        AccessControl created = accessControlService.createAccessControl(builder.build());
        return ResponseEntity.ok(created);
    }


    @Operation(summary = "Get all AccessControl records", responses = {
            @ApiResponse(responseCode = "200", description = "List of access control records retrieved successfully")
    })
    @GetMapping
    public ResponseEntity<List<AccessControl>> getAllAccessControls() {
        return ResponseEntity.ok(accessControlService.getAllAccessControls());
    }


    @Operation(summary = "Get AccessControl by ID", responses = {
            @ApiResponse(responseCode = "200", description = "AccessControl found"),
            @ApiResponse(responseCode = "404", description = "AccessControl not found")
    })
    @GetMapping("/{id}")
    public ResponseEntity<AccessControl> getAccessControlById(@PathVariable Long id) {
        Optional<AccessControl> accessControl = accessControlService.getAccessControlById(id);
        return accessControl.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }


    @Operation(summary = "Get AccessControl records for a specific vehicle", responses = {
            @ApiResponse(responseCode = "200", description = "List of access records for the vehicle retrieved successfully"),
            @ApiResponse(responseCode = "404", description = "Vehicle not found")
    })
    @GetMapping("/vehicle/{vehicleId}")
    public ResponseEntity<List<AccessControl>> getAccessControlsByVehicle(@PathVariable Long vehicleId) {
        List<AccessControl> records = accessControlService.getAccessControlsByVehicle(vehicleId);
        return ResponseEntity.ok(records);
    }


    @Operation(summary = "Update an AccessControl record", responses = {
            @ApiResponse(responseCode = "200", description = "AccessControl updated successfully"),
            @ApiResponse(responseCode = "404", description = "AccessControl not found")
    })
    @PutMapping("/{id}")
    public ResponseEntity<AccessControl> updateAccessControl(
            @PathVariable Long id,
            @RequestBody AccessControl accessControl) {
        try {
            AccessControl updated = accessControlService.updateAccessControl(id, accessControl);
            return ResponseEntity.ok(updated);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }


    @Operation(summary = "Delete an AccessControl record", responses = {
            @ApiResponse(responseCode = "204", description = "AccessControl deleted successfully"),
            @ApiResponse(responseCode = "404", description = "AccessControl not found")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAccessControl(@PathVariable Long id) {
        try {
            accessControlService.deleteAccessControl(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
