package es.backend.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.backend.entity.ParkingSpace;
import es.backend.service.ParkingSpaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;


@Tag(name = "ParkingSpace", description = "Parking Space management API")
@RestController
@RequestMapping("/parkingspace")
public class ParkingSpaceController {

	@Autowired
	private ParkingSpaceService parkingSpaceService;

	
	

	
	@Operation(summary = "Get a ParkingSpace by ID", responses = {
	@ApiResponse(responseCode = "200", description = "ParkingSpace found"),
	@ApiResponse(responseCode = "404", description = "ParkingSpace not found")
	})
	@Parameter(description = "ID of the ParkingSpace to retrieve")
	
	@GetMapping("/{id}")
	public ResponseEntity<ParkingSpace> getParkingSpaceById(@PathVariable Long id) {
		Optional<ParkingSpace> space = parkingSpaceService.getParkingSpaceById(id);
		return space.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
	}

	
	@Operation(summary = "Get all ParkingSpaces", responses = {
	@ApiResponse(responseCode = "200", description = "List of ParkingSpaces")
	})
	
	@GetMapping
	public ResponseEntity<List<ParkingSpace>> getAllParkingSpaces() {
		List<ParkingSpace> spaces = parkingSpaceService.getAllParkingSpaces();
		return ResponseEntity.ok(spaces);
	}

	
	@Operation(summary = "Update ParkingSpace information", responses = {
	@ApiResponse(responseCode = "200", description = "ParkingSpace updated successfully"),
	@ApiResponse(responseCode = "404", description = "ParkingSpace not found")
	})
	@Parameter(description = "ID of the ParkingSpace to update")
	
	@PutMapping("/{id}")
	public ResponseEntity<ParkingSpace> updateParkingSpace(@PathVariable Long id, @RequestBody ParkingSpace parkingSpace) {
		ParkingSpace updated = parkingSpaceService.updateParkingSpace(id, parkingSpace);
		return ResponseEntity.ok(updated);
	}
    
    @Operation(summary = "Update ParkingSpace status", responses = {
    @ApiResponse(responseCode = "200", description = "ParkingSpace status updated successfully"),
    @ApiResponse(responseCode = "400", description = "Invalid status value"),
    @ApiResponse(responseCode = "404", description = "ParkingSpace not found")
    })
    @Parameter(description = "ID of the ParkingSpace to update")
    
    @PutMapping("/{id}/status")
    public ResponseEntity<ParkingSpace> updateParkingSpaceStatus(@PathVariable Long id, @RequestBody String status) {
        try {
            ParkingSpace updated = parkingSpaceService.updateParkingSpaceStatus(id, es.backend.enums.ParkingStatus.valueOf(status));
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

	
	@Operation(summary = "Delete a ParkingSpace by ID", responses = {
	@ApiResponse(responseCode = "204", description = "ParkingSpace deleted successfully"),
	@ApiResponse(responseCode = "404", description = "ParkingSpace not found")
	})
	@Parameter(description = "ID of the ParkingSpace to delete")
	
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteParkingSpace(@PathVariable Long id) {
		try {
			parkingSpaceService.deleteParkingSpace(id);
			return ResponseEntity.noContent().build();
		} catch (Exception e) {
			return ResponseEntity.notFound().build();
		}
	}
}
