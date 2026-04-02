package es.backend.unit;

import es.backend.entity.User;
import es.backend.entity.Vehicle;
import es.backend.repositories.VehicleRepository;
import es.backend.repositories.UserRepository;
import es.backend.service.impl.VehicleServiceImpl;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.Tracer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VehicleServiceImplTest {

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private Tracer tracer;

    @Mock
    private Span span;

    @Mock
    private SpanBuilder spanBuilder;

    @InjectMocks
    private VehicleServiceImpl vehicleService;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        when(tracer.spanBuilder(anyString())).thenReturn(spanBuilder);
        when(spanBuilder.startSpan()).thenReturn(span);

        when(span.setAttribute(anyString(), any())).thenReturn(span);
        doNothing().when(span).end();

        vehicleService = new VehicleServiceImpl(vehicleRepository, tracer);
    }

    @Test
    void createVehicle_ShouldSaveVehicle() {
        Vehicle vehicle = new Vehicle();
        vehicle.setLicensePlate("AA-11-BB");

        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(i -> i.getArgument(0));

        Vehicle result = vehicleService.createVehicle(vehicle);

        assertEquals("AA-11-BB", result.getLicensePlate());
        verify(vehicleRepository).save(vehicle);
    }

    @Test
    void getVehiclesByUserId_ShouldReturnUserVehicles() {
        Vehicle v1 = new Vehicle();
        v1.setLicensePlate("11-AA-22");

        when(vehicleRepository.findByOwnerId(1L)).thenReturn(List.of(v1));

        List<Vehicle> result = vehicleService.getVehiclesByUserId(1L);

        assertEquals(1, result.size());
        assertEquals("11-AA-22", result.get(0).getLicensePlate());
    }

    @Test
    void deleteVehicle_ShouldCallRepositoryDelete() {
        vehicleService.deleteVehicle(2L);

        verify(vehicleRepository).deleteById(2L);
    }

    @Test
    void deleteVehicle_ShouldNotThrowIfIdNotExists() {
        doNothing().when(vehicleRepository).deleteById(99L);

        assertDoesNotThrow(() -> vehicleService.deleteVehicle(99L));
    }

    @Test
    void getVehicleById_ShouldReturnVehicleIfExists() {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);
        vehicle.setLicensePlate("CC-22-DD");

        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle));

        Optional<Vehicle> result = vehicleService.getVehicleById(1L);

        assertTrue(result.isPresent());
        assertEquals("CC-22-DD", result.get().getLicensePlate());
    }

    @Test
    void getAllVehicles_ShouldReturnAllVehicles() {
        when(vehicleRepository.findAll()).thenReturn(List.of(new Vehicle(), new Vehicle()));

        List<Vehicle> result = vehicleService.getAllVehicles();

        assertEquals(2, result.size());
        verify(vehicleRepository).findAll();
    }

    @Test
    void updateVehicle_ShouldUpdateExistingVehicle() {
        Vehicle existing = new Vehicle();
        existing.setId(1L);
        existing.setLicensePlate("OLD-11-AA");
        existing.setColor("Blue");

        Vehicle updatedDetails = new Vehicle();
        updatedDetails.setLicensePlate("NEW-22-BB");
        updatedDetails.setMake("Tesla");
        updatedDetails.setModel("Model Y");
        updatedDetails.setColor("Red");

        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(i -> i.getArgument(0));

        Vehicle result = vehicleService.updateVehicle(1L, updatedDetails);

        assertEquals("NEW-22-BB", result.getLicensePlate());
        assertEquals("Tesla", result.getMake());
        assertEquals("Model Y", result.getModel());
        assertEquals("Red", result.getColor());
        verify(vehicleRepository).save(existing);
    }

    @Test
    void updateVehicle_ShouldThrowIfNotFound() {
        when(vehicleRepository.findById(99L)).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                vehicleService.updateVehicle(99L, new Vehicle())
        );

        assertEquals("Vehicle not found", ex.getMessage());
        verify(vehicleRepository, never()).save(any());
    }
}

