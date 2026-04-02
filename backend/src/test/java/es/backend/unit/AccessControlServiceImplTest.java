package es.backend.unit;

import es.backend.entity.AccessControl;
import es.backend.repositories.AccessControlRepository;
import es.backend.service.impl.AccessControlServiceImpl;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.Tracer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccessControlServiceImplTest {

    @Mock
    private AccessControlRepository accessControlRepository;

    @Mock
    private Tracer tracer;

    @Mock
    private Span span;

    @Mock
    private SpanBuilder spanBuilder;

    @InjectMocks
    private AccessControlServiceImpl accessControlService;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        when(tracer.spanBuilder(anyString())).thenReturn(spanBuilder);
        when(spanBuilder.startSpan()).thenReturn(span);

        when(span.setAttribute(anyString(), any())).thenReturn(span);
        when(span.setStatus(any(), anyString())).thenReturn(span);
        when(span.recordException(any())).thenReturn(span);
        doNothing().when(span).end();

        accessControlService = new AccessControlServiceImpl(accessControlRepository, tracer);
    }

    @Test
    void createAccessControl_ShouldSaveRecord() {
        AccessControl ac = new AccessControl();
        ac.setTimestamp(LocalDateTime.now());

        when(accessControlRepository.save(any(AccessControl.class))).thenAnswer(invocation -> {
            AccessControl acSaved = invocation.getArgument(0);
            acSaved.setId(1L);
            return acSaved;
        });

        AccessControl result = accessControlService.createAccessControl(ac);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        verify(accessControlRepository).save(ac);
    }

    @Test
    void getAccessControlById_ShouldReturnIfExists() {
        AccessControl ac = new AccessControl();
        ac.setId(1L);

        when(accessControlRepository.findById(1L)).thenReturn(Optional.of(ac));

        Optional<AccessControl> result = accessControlService.getAccessControlById(1L);

        assertTrue(result.isPresent());
        assertEquals(1L, result.get().getId());
    }

    @Test
    void getAllAccessControls_ShouldReturnAllRecords() {
        when(accessControlRepository.findAll()).thenReturn(List.of(new AccessControl(), new AccessControl()));

        List<AccessControl> result = accessControlService.getAllAccessControls();

        assertEquals(2, result.size());
        verify(accessControlRepository).findAll();
    }

    @Test
    void deleteAccessControl_ShouldCallRepositoryDelete() {
        doNothing().when(accessControlRepository).deleteById(1L);

        accessControlService.deleteAccessControl(1L);

        verify(accessControlRepository).deleteById(1L);
    }

    @Test
    void getLastAccessByVehicle_ShouldReturnLastRecord() {
        AccessControl ac1 = new AccessControl();
        AccessControl ac2 = new AccessControl();
        when(accessControlRepository.findByVehicleIdOrderByTimestampDesc(1L))
                .thenReturn(List.of(ac1, ac2));

        Optional<AccessControl> result = accessControlService.getLastAccessByVehicle(1L);

        assertTrue(result.isPresent());
        assertEquals(ac1, result.get());
        verify(accessControlRepository).findByVehicleIdOrderByTimestampDesc(1L);
    }

    @Test
    void getLastAccessByVehicle_ShouldReturnEmptyIfNoRecords() {
        when(accessControlRepository.findByVehicleIdOrderByTimestampDesc(1L))
                .thenReturn(List.of());

        Optional<AccessControl> result = accessControlService.getLastAccessByVehicle(1L);

        assertTrue(result.isEmpty());
    }

    @Test
    void getAccessControlsByVehicle_ShouldReturnList() {
        when(accessControlRepository.findByVehicleId(1L))
                .thenReturn(List.of(new AccessControl(), new AccessControl()));

        List<AccessControl> result = accessControlService.getAccessControlsByVehicle(1L);

        assertEquals(2, result.size());
        verify(accessControlRepository).findByVehicleId(1L);
    }

    @Test
    void updateAccessControl_ShouldUpdateExistingRecord() {
        AccessControl existing = new AccessControl();
        existing.setId(1L);

        AccessControl updated = new AccessControl();
        updated.setTimestamp(LocalDateTime.now());

        when(accessControlRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(accessControlRepository.save(any(AccessControl.class))).thenAnswer(i -> i.getArgument(0));

        AccessControl result = accessControlService.updateAccessControl(1L, updated);

        assertEquals(updated.getTimestamp(), result.getTimestamp());
        verify(accessControlRepository).save(existing);
    }

    @Test
    void updateAccessControl_ShouldThrowExceptionIfNotFound() {
        when(accessControlRepository.findById(99L)).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                accessControlService.updateAccessControl(99L, new AccessControl())
        );

        assertEquals("AccessControl not found", ex.getMessage());
    }
}
