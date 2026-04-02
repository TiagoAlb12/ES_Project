package es.backend.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import es.backend.entity.ParkingZone;
import es.backend.service.ParkingZoneService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;


@Tag(name = "ParkingZone", description = "Parking Zone management API")
@RestController
@RequestMapping("/parkingzone")
public class ParkingZoneController {

	@Autowired
	private ParkingZoneService parkingZoneService;
    

    @Operation(summary = "Create a ParkingZone", responses = {
    @ApiResponse(responseCode = "200", description = "ParkingZone created successfully")
    })
	@PostMapping
	public ResponseEntity<ParkingZone> createParkingZone(@RequestBody ParkingZone parkingZone) {
		ParkingZone created = parkingZoneService.createParkingZone(parkingZone);
		return ResponseEntity.ok(created);
	}



	 @Operation(summary = "Get a ParkingZone by ID", responses = {
	 @ApiResponse(responseCode = "200", description = "ParkingZone found"),
	 @ApiResponse(responseCode = "404", description = "ParkingZone not found")
	 })
	 @Parameter(description = "ID of the ParkingZone to retrieve")
                                                                        
	@GetMapping("/{id}")
	public ResponseEntity<ParkingZone> getParkingZoneById(@PathVariable Long id) {
		Optional<ParkingZone> zone = parkingZoneService.getParkingZoneById(id);
		return zone.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
	}

	
	 
	 @Operation(summary = "Get all ParkingZones", responses = {
	 @ApiResponse(responseCode = "200", description = "List of ParkingZones")
	 })
	 
	@GetMapping
	public ResponseEntity<List<ParkingZone>> getAllParkingZones() {
		List<ParkingZone> zones = parkingZoneService.getAllParkingZones();
		return ResponseEntity.ok(zones);
	}

	@Operation(summary = "Update ParkingZone information", responses = {
	 @ApiResponse(responseCode = "200", description = "ParkingZone updated successfully"),
	 @ApiResponse(responseCode = "404", description = "ParkingZone not found")
	})
	
	@Parameter(description = "ID of the ParkingZone to update")
	@PutMapping("/{id}")
	public ResponseEntity<ParkingZone> updateParkingZone(@PathVariable Long id, @RequestBody ParkingZone parkingZone) {
		try {
			ParkingZone updated = parkingZoneService.updateParkingZone(id, parkingZone);
			return ResponseEntity.ok(updated);
		} catch (RuntimeException e) {
			return ResponseEntity.notFound().build();
		}
	}

	
	/*  
	 @Operation(summary = "Update ParkingZone spaces", responses = {
	 @ApiResponse(responseCode = "200", description = "ParkingZone spaces updated successfully"),
	 @ApiResponse(responseCode = "404", description = "ParkingZone not found")
	 })
	 @Parameter(description = "ID of the ParkingZone to update spaces")
	 

	@PutMapping("/{id}/spaces")
	public ResponseEntity<ParkingZone> updateParkingZoneSpaces(@PathVariable Long id, @RequestBody ParkingZone parkingZone, @RequestBody List<ParkingSpace> parkingSpaces) {
		ParkingZone updated = parkingZoneService.updateParkingZoneParkingSpaces(id, parkingZone, parkingSpaces);
		return ResponseEntity.ok(updated);
	}*/

	
	
	@Operation(summary = "Delete a ParkingZone by ID", responses = {
	@ApiResponse(responseCode = "204", description = "ParkingZone deleted successfully"),
	@ApiResponse(responseCode = "404", description = "ParkingZone not found")
	})
	@Parameter(description = "ID of the ParkingZone to delete")
	 
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteParkingZone(@PathVariable Long id) {
		try {
			parkingZoneService.deleteParkingZone(id);
			return ResponseEntity.noContent().build();
		} catch (Exception e) {
			return ResponseEntity.notFound().build();
		}
	}


	@Operation(summary = "Toggle availability of a specific ParkingSpace in a zone", responses = {
		@ApiResponse(responseCode = "200", description = "ParkingSpace toggled successfully"),
		@ApiResponse(responseCode = "404", description = "ParkingZone or ParkingSpace not found")
	})
	@Parameter(description = "ID of the ParkingZone and space number to toggle")
	@PutMapping("/{zoneId}/toggle/{spaceNumber}")
	public ResponseEntity<ParkingZone> toggleParkingSpaceAvailability(
			@PathVariable Long zoneId, 
			@PathVariable int spaceNumber) {
		try {
			ParkingZone updatedZone = parkingZoneService.toggleSpaceAvailability(zoneId, spaceNumber);
			return ResponseEntity.ok(updatedZone);
		} catch (Exception e) {
			return ResponseEntity.notFound().build();
		}
	}
}
