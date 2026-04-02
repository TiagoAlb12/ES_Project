package es.backend.unit;

import es.backend.entity.ParkingSpace;
import es.backend.entity.ParkingZone;
import es.backend.repositories.ParkingZoneRepository;
import es.backend.service.ParkingSpaceService;
import es.backend.service.impl.ParkingZoneServiceImpl;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.Tracer;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ParkingZoneServiceImplTest {

    @Mock
    private ParkingZoneRepository parkingZoneRepository;

    @Mock
    private ParkingSpaceService parkingSpaceService;

    @Mock
    private Tracer tracer;

    @Mock
    private Span span;

    @Mock
    private SpanBuilder spanBuilder;

    @InjectMocks
    private ParkingZoneServiceImpl parkingZoneService;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        when(tracer.spanBuilder(anyString())).thenReturn(spanBuilder);
        when(spanBuilder.startSpan()).thenReturn(span);

        when(span.setAttribute(anyString(), any())).thenReturn(span);
        when(span.setStatus(any(), anyString())).thenReturn(span);
        when(span.recordException(any())).thenReturn(span);
        doNothing().when(span).end();

        parkingZoneService = new ParkingZoneServiceImpl(parkingZoneRepository, parkingSpaceService, tracer);
    }

    @Test
    void createParkingZone_ShouldSaveAndReturnEntity() {
        ParkingZone zone = new ParkingZone();
        zone.setName("Zone A");
        zone.setCapacity(20);

        when(parkingZoneRepository.save(any(ParkingZone.class))).thenAnswer(i -> i.getArgument(0));

        ParkingZone result = parkingZoneService.createParkingZone(zone);

        assertEquals("Zone A", result.getName());
        assertEquals(20, result.getCapacity());
        verify(parkingZoneRepository).save(zone);
    }

    @Test
    void getParkingZoneById_ShouldReturnIfExists() {
        ParkingZone zone = spy(new ParkingZone());
        zone.setId(1L);
        when(parkingZoneRepository.findById(1L)).thenReturn(Optional.of(zone));

        Optional<ParkingZone> result = parkingZoneService.getParkingZoneById(1L);

        assertTrue(result.isPresent());
        verify(zone).updateTransientCounts();
    }

    @Test
    void getParkingZoneById_ShouldReturnEmptyIfNotFound() {
        when(parkingZoneRepository.findById(99L)).thenReturn(Optional.empty());

        Optional<ParkingZone> result = parkingZoneService.getParkingZoneById(99L);

        assertTrue(result.isEmpty());
    }

    @Test
    void getAllParkingZones_ShouldReturnAllZones() {
        ParkingZone zone = spy(new ParkingZone());
        when(parkingZoneRepository.findAll()).thenReturn(List.of(zone));

        List<ParkingZone> result = parkingZoneService.getAllParkingZones();

        assertEquals(1, result.size());
        verify(zone).updateTransientCounts();
    }

    @Test
    void deleteParkingZone_ShouldDeleteIfExists() {
        when(parkingZoneRepository.existsById(1L)).thenReturn(true);
        doNothing().when(parkingZoneRepository).deleteById(1L);

        parkingZoneService.deleteParkingZone(1L);

        verify(parkingZoneRepository).deleteById(1L);
    }

    @Test
    void deleteParkingZone_ShouldThrowIfNotExists() {
        when(parkingZoneRepository.existsById(99L)).thenReturn(false);

        assertThrows(EntityNotFoundException.class, () -> parkingZoneService.deleteParkingZone(99L));

        verify(parkingZoneRepository, never()).deleteById(anyLong());
    }

    @Test
    void updateParkingZone_ShouldUpdateExistingZone() {
        ParkingZone existing = spy(new ParkingZone());
        existing.setId(1L);
        existing.setName("Old Zone");
        existing.setCapacity(10);

        ParkingZone updatedDetails = new ParkingZone();
        updatedDetails.setName("New Zone");
        updatedDetails.setCapacity(20);

        when(parkingZoneRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(parkingZoneRepository.save(any(ParkingZone.class))).thenAnswer(i -> i.getArgument(0));

        ParkingZone result = parkingZoneService.updateParkingZone(1L, updatedDetails);

        assertEquals("New Zone", result.getName());
        verify(existing).generateSpaces();
        verify(existing).updateTransientCounts();
    }

    @Test
    void updateParkingZone_ShouldThrowIfNotFound() {
        when(parkingZoneRepository.findById(99L)).thenReturn(Optional.empty());

        ParkingZone zone = new ParkingZone();
        zone.setCapacity(10);

        assertThrows(EntityNotFoundException.class, () ->
                parkingZoneService.updateParkingZone(99L, zone)
        );

        verify(parkingZoneRepository, never()).save(any());
    }

    @Test
    void createParkingZone_ShouldCallGenerateAndUpdateMethods() {
        ParkingZone zone = spy(new ParkingZone());
        zone.setName("Spy Zone");
        zone.setCapacity(5);

        when(parkingZoneRepository.save(any(ParkingZone.class))).thenAnswer(i -> i.getArgument(0));
        when(parkingSpaceService.createParkingSpace(any())).thenAnswer(i -> i.getArgument(0));

        ParkingZone result = parkingZoneService.createParkingZone(zone);

        assertEquals("Spy Zone", result.getName());
        verify(parkingZoneRepository).save(zone);
        verify(parkingSpaceService, times(5)).createParkingSpace(any(ParkingSpace.class));
    }

    @Test
    void toggleSpaceAvailability_ShouldThrowUnsupportedOperationException() {
        assertThrows(EntityNotFoundException.class, () -> {
            parkingZoneService.toggleSpaceAvailability(1L, 1);
        });
    }

    @Test
    void toggleSpaceAvailability_ShouldSetSpaceToOccupied_WhenFree() {
        ParkingSpace space = new ParkingSpace();
        space.setNumber("Space 1");
        space.setStatus(es.backend.enums.ParkingStatus.FREE);

        ParkingZone zone = new ParkingZone();
        zone.setId(1L);
        zone.setName("Zone A");
        zone.setSpaces(List.of(space));

        when(parkingZoneRepository.findById(1L)).thenReturn(Optional.of(zone));
        when(parkingZoneRepository.save(any(ParkingZone.class))).thenAnswer(i -> i.getArgument(0));

        ParkingZone result = parkingZoneService.toggleSpaceAvailability(1L, 1);

        assertEquals(es.backend.enums.ParkingStatus.OCCUPIED, result.getSpaces().get(0).getStatus());
        verify(parkingZoneRepository).save(zone);
    }

    @Test
    void toggleSpaceAvailability_ShouldSetSpaceToFree_WhenOccupied() {
        ParkingSpace space = new ParkingSpace();
        space.setNumber("Space 1");
        space.setStatus(es.backend.enums.ParkingStatus.OCCUPIED);

        ParkingZone zone = new ParkingZone();
        zone.setId(1L);
        zone.setName("Zone A");
        zone.setSpaces(List.of(space));

        when(parkingZoneRepository.findById(1L)).thenReturn(Optional.of(zone));
        when(parkingZoneRepository.save(any(ParkingZone.class))).thenAnswer(i -> i.getArgument(0));

        ParkingZone result = parkingZoneService.toggleSpaceAvailability(1L, 1);

        assertEquals(es.backend.enums.ParkingStatus.FREE, result.getSpaces().get(0).getStatus());
        verify(parkingZoneRepository).save(zone);
    }

    @Test
    void toggleSpaceAvailability_ShouldThrowIfSpaceNotFoundInZone() {
        ParkingZone zone = new ParkingZone();
        zone.setId(1L);
        zone.setName("Zone A");
        zone.setSpaces(List.of());

        when(parkingZoneRepository.findById(1L)).thenReturn(Optional.of(zone));

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class, () -> {
            parkingZoneService.toggleSpaceAvailability(1L, 1);
        });

        assertTrue(ex.getMessage().contains("Space number 1 not found"));
        verify(parkingZoneRepository, never()).save(any());
    }
}
