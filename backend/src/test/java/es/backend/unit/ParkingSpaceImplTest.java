package es.backend.unit;

import es.backend.entity.ParkingSpace;
import es.backend.enums.ParkingStatus;
import es.backend.repositories.ParkingSpaceRepository;
import es.backend.service.impl.ParkingSpaceImpl;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.Tracer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ParkingSpaceImplTest {

    @Mock
    private ParkingSpaceRepository parkingSpaceRepository;

    @Mock
    private Tracer tracer;

    @Mock
    private Span span;

    @Mock
    private SpanBuilder spanBuilder;

    @InjectMocks
    private ParkingSpaceImpl parkingSpaceService;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        when(tracer.spanBuilder(anyString())).thenReturn(spanBuilder);
        when(spanBuilder.startSpan()).thenReturn(span);

        when(span.setAttribute(anyString(), any())).thenReturn(span);
        when(span.setStatus(any(), anyString())).thenReturn(span);
        when(span.recordException(any())).thenReturn(span);
        doNothing().when(span).end();

        parkingSpaceService = new ParkingSpaceImpl(parkingSpaceRepository, tracer);
    }

    @Test
    void createParkingSpace_ShouldSaveAndReturnEntity() {
        ParkingSpace space = new ParkingSpace();
        space.setNumber("A1");
        space.setStatus(ParkingStatus.FREE);

        when(parkingSpaceRepository.save(any(ParkingSpace.class))).thenAnswer(invocation -> {
            ParkingSpace ps = invocation.getArgument(0);
            ps.setId(1L);
            return ps;
        });

        ParkingSpace result = parkingSpaceService.createParkingSpace(space);

        assertEquals("A1", result.getNumber());
        assertEquals(1L, result.getId());
        verify(parkingSpaceRepository).save(space);
    }

    @Test
    void updateParkingSpaceStatus_ShouldChangeStatusIfExists() {
        ParkingSpace space = new ParkingSpace();
        space.setId(1L);
        space.setStatus(ParkingStatus.FREE);

        when(parkingSpaceRepository.findById(1L)).thenReturn(Optional.of(space));
        when(parkingSpaceRepository.save(any(ParkingSpace.class))).thenAnswer(i -> i.getArgument(0));

        ParkingSpace result = parkingSpaceService.updateParkingSpaceStatus(1L, ParkingStatus.OCCUPIED);

        assertEquals(ParkingStatus.OCCUPIED, result.getStatus());
        verify(parkingSpaceRepository).save(space);
    }

    @Test
    void updateParkingSpaceStatus_ShouldThrowIfNotFound() {
        when(parkingSpaceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () ->
                parkingSpaceService.updateParkingSpaceStatus(99L, ParkingStatus.OCCUPIED)
        );

        verify(parkingSpaceRepository, never()).save(any());
    }

    @Test
    void getAllParkingSpaces_ShouldReturnAll() {
        when(parkingSpaceRepository.findAll()).thenReturn(List.of(new ParkingSpace(), new ParkingSpace()));

        List<ParkingSpace> result = parkingSpaceService.getAllParkingSpaces();

        assertEquals(2, result.size());
        verify(parkingSpaceRepository).findAll();
    }

    @Test
    void updateParkingSpace_ShouldUpdateExistingSpace() {
        ParkingSpace existing = new ParkingSpace();
        existing.setId(1L);
        existing.setNumber("A1");

        ParkingSpace updated = new ParkingSpace();
        updated.setNumber("B2");

        when(parkingSpaceRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(parkingSpaceRepository.save(any(ParkingSpace.class))).thenAnswer(i -> i.getArgument(0));

        ParkingSpace result = parkingSpaceService.updateParkingSpace(1L, updated);

        assertEquals("B2", result.getNumber());
        verify(parkingSpaceRepository).save(existing);
    }

    @Test
    void updateParkingSpace_ShouldThrowIfNotFound() {
        when(parkingSpaceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () ->
                parkingSpaceService.updateParkingSpace(99L, new ParkingSpace())
        );

        verify(parkingSpaceRepository, never()).save(any());
    }

    @Test
    void deleteParkingSpace_ShouldCallRepositoryDelete() {
        doNothing().when(parkingSpaceRepository).deleteById(1L);

        parkingSpaceService.deleteParkingSpace(1L);

        verify(parkingSpaceRepository).deleteById(1L);
    }

    @Test
    void getParkingSpaceById_ShouldReturnIfExists() {
        ParkingSpace space = new ParkingSpace();
        space.setId(1L);

        when(parkingSpaceRepository.findById(1L)).thenReturn(Optional.of(space));

        Optional<ParkingSpace> result = parkingSpaceService.getParkingSpaceById(1L);

        assertTrue(result.isPresent());
        assertEquals(1L, result.get().getId());
        verify(parkingSpaceRepository).findById(1L);
    }

    @Test
    void getParkingSpaceById_ShouldReturnEmptyIfNotFound() {
        when(parkingSpaceRepository.findById(99L)).thenReturn(Optional.empty());

        Optional<ParkingSpace> result = parkingSpaceService.getParkingSpaceById(99L);

        assertTrue(result.isEmpty());
        verify(parkingSpaceRepository).findById(99L);
    }
}
