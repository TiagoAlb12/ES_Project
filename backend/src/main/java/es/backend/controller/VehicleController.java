package es.backend.controller;

import es.backend.entity.User;
import es.backend.entity.Vehicle;
import es.backend.repositories.UserRepository;
import es.backend.service.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

@Tag(name = "Vehicle", description = "Vehicle management API")
@RestController
@RequestMapping("/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;
    private final UserRepository userRepository;

    @Value("${upload.path:./uploads}")
    private String uploadBaseDir;

    @Value("${vehicle.upload.dir:vehicles}")
    private String vehicleUploadDir;

    public VehicleController(VehicleService vehicleService, UserRepository userRepository) {
        this.vehicleService = vehicleService;
        this.userRepository = userRepository;
    }

    private String getVehicleUploadDir() {
        return uploadBaseDir + File.separator + vehicleUploadDir;
    }

    @Operation(summary = "Create a new Vehicle", responses = {
            @ApiResponse(responseCode = "200", description = "Vehicle created successfully")
    })
    @PostMapping(consumes = {"multipart/form-data"})
    public ResponseEntity<?> createVehicle(
            @RequestParam("make") String make,
            @RequestParam("model") String model,
            @RequestParam("licensePlate") String licensePlate,
            @RequestParam(value = "color", required = false) String color,
            @RequestParam("ownerId") Long ownerId,
            @RequestParam(value = "images", required = false) List<MultipartFile> images
    ) {
        try {
            Optional<User> userOpt = userRepository.findById(ownerId);
            if (userOpt.isEmpty()) {
                return ResponseEntity.badRequest().body("Owner not found");
            }

            String vehicleDir = getVehicleUploadDir();
            File dir = new File(vehicleDir);
            if (!dir.exists()) dir.mkdirs();

            List<String> imagePaths = new ArrayList<>();
            if (images != null) {
                for (MultipartFile image : images) {
                    if (!image.isEmpty()) {
                        String fileName = UUID.randomUUID() + "_" + image.getOriginalFilename();
                        Path filePath = Paths.get(vehicleDir, fileName);
                        Files.copy(image.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
                        imagePaths.add("/uploads/" + vehicleUploadDir + "/" + fileName);
                    }
                }
            }

            Vehicle vehicle = Vehicle.builder()
                    .make(make)
                    .model(model)
                    .licensePlate(licensePlate)
                    .color(color)
                    .images(imagePaths)
                    .owner(userOpt.get())
                    .build();

            Vehicle created = vehicleService.createVehicle(vehicle);
            return ResponseEntity.ok(created);
        } catch (IOException e) {
            return ResponseEntity.internalServerError().body("Error saving images: " + e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Error creating vehicle: " + e.getMessage());
        }
    }

    @GetMapping
    public ResponseEntity<List<Vehicle>> getAllVehicles() {
        return ResponseEntity.ok(vehicleService.getAllVehicles());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Vehicle> getVehicleById(@PathVariable Long id) {
        Optional<Vehicle> vehicle = vehicleService.getVehicleById(id);
        return vehicle.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Vehicle>> getVehiclesByUserId(@PathVariable Long userId) {
        return ResponseEntity.ok(vehicleService.getVehiclesByUserId(userId));
    }

    @PutMapping(value = "/{id}", consumes = {"multipart/form-data"})
    public ResponseEntity<?> updateVehicle(
            @PathVariable Long id,
            @RequestParam("make") String make,
            @RequestParam("model") String model,
            @RequestParam("licensePlate") String licensePlate,
            @RequestParam(value = "color", required = false) String color,
            @RequestParam(value = "images", required = false) List<MultipartFile> images
    ) {
        try {
            Vehicle existing = vehicleService.getVehicleById(id)
                    .orElseThrow(() -> new RuntimeException("Vehicle not found"));

            List<String> imagePaths = new ArrayList<>(Optional.ofNullable(existing.getImages()).orElse(new ArrayList<>()));

            if (images != null) {
                String vehicleDir = getVehicleUploadDir();
                File dir = new File(vehicleDir);
                if (!dir.exists()) dir.mkdirs();

                for (MultipartFile image : images) {
                    if (!image.isEmpty()) {
                        String fileName = UUID.randomUUID() + "_" + image.getOriginalFilename();
                        Path filePath = Paths.get(vehicleDir, fileName);
                        Files.copy(image.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
                        imagePaths.add("/uploads/" + vehicleUploadDir + "/" + fileName);
                    }
                }
            }

            existing.setMake(make);
            existing.setModel(model);
            existing.setLicensePlate(licensePlate);
            existing.setColor(color);
            existing.setImages(imagePaths);

            Vehicle updated = vehicleService.createVehicle(existing);
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Error updating vehicle: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteVehicle(@PathVariable Long id) {
        try {
            vehicleService.deleteVehicle(id);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }
}