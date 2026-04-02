package es.backend.unit;

import es.backend.entity.ParkingPass;
import es.backend.entity.ParkingSpace;
import es.backend.enums.ParkingStatus;
import es.backend.repositories.ParkingPassRepository;
import es.backend.service.ParkingSpaceService;
import es.backend.service.ParkingStatusScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class ParkingStatusSchedulerTest {

    @Mock
    private ParkingPassRepository parkingPassRepository;

    @Mock
    private ParkingSpaceService parkingSpaceService;

    @InjectMocks
    private ParkingStatusScheduler scheduler;

    private ParkingPass validPass;
    private ParkingSpace reservedSpace;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        reservedSpace = new ParkingSpace();
        reservedSpace.setId(1L);
        reservedSpace.setNumber("A1");
        reservedSpace.setStatus(ParkingStatus.RESERVED);

        validPass = new ParkingPass();
        validPass.setId(100L);
        validPass.setValidFrom(LocalDateTime.now().minusMinutes(5));
        validPass.setSpace(reservedSpace);
    }

    @Test
    void shouldDoNothingWhenNoPassesExist() {
        when(parkingPassRepository.findAll()).thenReturn(List.of());

        scheduler.updateParkingSpaceStatuses();

        verify(parkingSpaceService, never()).updateParkingSpaceStatus(anyLong(), any());
    }

    @Test
    void shouldDoNothingWhenNoPassesNeedActivation() {
        ParkingPass futurePass = new ParkingPass();
        futurePass.setValidFrom(LocalDateTime.now().plusMinutes(10));
        futurePass.setSpace(reservedSpace);

        when(parkingPassRepository.findAll()).thenReturn(List.of(futurePass));

        scheduler.updateParkingSpaceStatuses();

        verify(parkingSpaceService, never()).updateParkingSpaceStatus(anyLong(), any());
    }

    @Test
    void shouldActivateReservedSpacesWhenValid() {
        validPass.setValidUntil(LocalDateTime.now().plusMinutes(30));

        when(parkingPassRepository.findByReservationDate(any()))
                .thenReturn(List.of(validPass));

        when(parkingPassRepository.findCurrentlyActiveReservations(any()))
                .thenReturn(List.of());

        scheduler.updateParkingSpaceStatuses();

        verify(parkingSpaceService).updateParkingSpaceStatus(reservedSpace.getId(), ParkingStatus.OCCUPIED);
    }

    @Test
    void shouldIgnorePassesWithNullSpace() {
        ParkingPass nullSpacePass = new ParkingPass();
        nullSpacePass.setValidFrom(LocalDateTime.now().minusMinutes(5));
        nullSpacePass.setSpace(null);

        when(parkingPassRepository.findAll()).thenReturn(List.of(nullSpacePass));

        scheduler.updateParkingSpaceStatuses();

        verify(parkingSpaceService, never()).updateParkingSpaceStatus(anyLong(), any());
    }

    @Test
    void shouldCatchExceptionAndContinueWhenUpdateFails() {
        when(parkingPassRepository.findAll()).thenReturn(List.of(validPass));
        doThrow(new RuntimeException("DB error"))
                .when(parkingSpaceService)
                .updateParkingSpaceStatus(anyLong(), any());

        assertDoesNotThrow(() -> scheduler.updateParkingSpaceStatuses());
    }

    @Test
    void shouldHandleMultiplePasses() {
        ParkingPass secondPass = new ParkingPass();
        ParkingSpace secondSpace = new ParkingSpace();
        secondSpace.setId(2L);
        secondSpace.setNumber("B2");
        secondSpace.setStatus(ParkingStatus.RESERVED);
        secondPass.setValidFrom(LocalDateTime.now().minusMinutes(1));
        secondPass.setSpace(secondSpace);

        validPass.setValidUntil(LocalDateTime.now().plusMinutes(30));
        secondPass.setValidUntil(LocalDateTime.now().plusMinutes(30));

        when(parkingPassRepository.findByReservationDate(any()))
                .thenReturn(List.of(validPass, secondPass));

        when(parkingPassRepository.findCurrentlyActiveReservations(any()))
                .thenReturn(List.of());

        scheduler.updateParkingSpaceStatuses();

        verify(parkingSpaceService, times(2)).updateParkingSpaceStatus(anyLong(), eq(ParkingStatus.OCCUPIED));
    }
}
