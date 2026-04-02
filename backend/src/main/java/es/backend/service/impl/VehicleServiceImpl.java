package es.backend.service.impl;

import es.backend.entity.Vehicle;
import es.backend.repositories.VehicleRepository;
import es.backend.service.VehicleService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class VehicleServiceImpl implements VehicleService {

    private final VehicleRepository vehicleRepository;
    private final Tracer tracer;

    public VehicleServiceImpl(VehicleRepository vehicleRepository, Tracer tracer) {
        this.vehicleRepository = vehicleRepository;
        this.tracer = tracer;
    }

    @Override
    public Vehicle createVehicle(Vehicle vehicle) {
        Span span = tracer.spanBuilder("VehicleService.createVehicle").startSpan();
        try {
            span.setAttribute("vehicle.license", vehicle.getLicensePlate());
            return vehicleRepository.save(vehicle);
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<Vehicle> getVehicleById(Long id) {
        Span span = tracer.spanBuilder("VehicleService.getVehicleById").startSpan();
        try {
            span.setAttribute("vehicle.id", id);
            return vehicleRepository.findById(id);
        } finally {
            span.end();
        }
    }

    @Override
    public List<Vehicle> getAllVehicles() {
        Span span = tracer.spanBuilder("VehicleService.getAllVehicles").startSpan();
        try {
            List<Vehicle> vehicles = vehicleRepository.findAll();
            span.setAttribute("vehicles.count", vehicles.size());
            return vehicles;
        } finally {
            span.end();
        }
    }

    @Override
    public List<Vehicle> getVehiclesByUserId(Long userId) {
        Span span = tracer.spanBuilder("VehicleService.getVehiclesByUserId").startSpan();
        try {
            span.setAttribute("user.id", userId);
            List<Vehicle> vehicles = vehicleRepository.findByOwnerId(userId);
            span.setAttribute("vehicles.count", vehicles.size());
            return vehicles;
        } finally {
            span.end();
        }
    }

    @Override
    public Vehicle updateVehicle(Long id, Vehicle vehicleDetails) {
        Span span = tracer.spanBuilder("VehicleService.updateVehicle").startSpan();
        try {
            span.setAttribute("vehicle.id", id);
            return vehicleRepository.findById(id)
                    .map(vehicle -> {
                        vehicle.setLicensePlate(vehicleDetails.getLicensePlate());
                        vehicle.setMake(vehicleDetails.getMake());
                        vehicle.setModel(vehicleDetails.getModel());
                        vehicle.setColor(vehicleDetails.getColor());
                        return vehicleRepository.save(vehicle);
                    })
                    .orElseThrow(() -> new RuntimeException("Vehicle not found"));
        } finally {
            span.end();
        }
    }

    @Override
    public void deleteVehicle(Long id) {
        Span span = tracer.spanBuilder("VehicleService.deleteVehicle").startSpan();
        try {
            span.setAttribute("vehicle.id", id);
            vehicleRepository.deleteById(id);
        } finally {
            span.end();
        }
    }
}
