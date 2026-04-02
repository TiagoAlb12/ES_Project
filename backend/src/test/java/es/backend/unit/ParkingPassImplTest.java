package es.backend.unit;

import es.backend.entity.ParkingPass;
import es.backend.repositories.ParkingPassRepository;
import es.backend.service.impl.ParkingPassImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ParkingPassImplTest {

    @Mock
    private ParkingPassRepository parkingPassRepository;

    @InjectMocks
    private ParkingPassImpl parkingPassService;

    private ParkingPass parkingPass;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        parkingPass = ParkingPass.builder()
                .id(1L)
                .validFrom(LocalDateTime.now())
                .validUntil(LocalDateTime.now().plusDays(1))
                .build();
    }

    @Test
    void createParkingPass_ShouldSaveAndReturnEntity() {
        when(parkingPassRepository.save(any(ParkingPass.class))).thenAnswer(i -> i.getArgument(0));

        ParkingPass result = parkingPassService.createParkingPass(parkingPass);

        assertNotNull(result);
        verify(parkingPassRepository).save(parkingPass);
    }

    @Test
    void getParkingPassById_ShouldReturnIfExists() {
        when(parkingPassRepository.findById(1L)).thenReturn(Optional.of(parkingPass));

        Optional<ParkingPass> result = parkingPassService.getParkingPassById(1L);

        assertTrue(result.isPresent());
        assertEquals(1L, result.get().getId());
        verify(parkingPassRepository).findById(1L);
    }

    @Test
    void getParkingPassById_ShouldReturnEmptyIfNotFound() {
        when(parkingPassRepository.findById(99L)).thenReturn(Optional.empty());

        Optional<ParkingPass> result = parkingPassService.getParkingPassById(99L);

        assertTrue(result.isEmpty());
        verify(parkingPassRepository).findById(99L);
    }

    @Test
    void getAllParkingPasses_ShouldReturnList() {
        when(parkingPassRepository.findAll()).thenReturn(List.of(new ParkingPass(), new ParkingPass()));

        List<ParkingPass> result = parkingPassService.getAllParkingPasses();

        assertEquals(2, result.size());
        verify(parkingPassRepository).findAll();
    }

    @Test
    void updateParkingPass_ShouldUpdateExisting() {
        ParkingPass updated = ParkingPass.builder()
                .validFrom(LocalDateTime.now())
                .validUntil(LocalDateTime.now().plusDays(2))
                .build();

        when(parkingPassRepository.findById(1L)).thenReturn(Optional.of(parkingPass));
        when(parkingPassRepository.save(any(ParkingPass.class))).thenAnswer(i -> i.getArgument(0));

        ParkingPass result = parkingPassService.updateParkingPass(1L, updated);

        assertEquals(updated.getValidUntil(), result.getValidUntil());
        verify(parkingPassRepository).save(parkingPass);
    }

    @Test
    void updateParkingPass_ShouldThrowExceptionIfNotFound() {
        when(parkingPassRepository.findById(99L)).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                parkingPassService.updateParkingPass(99L, parkingPass)
        );

        assertEquals("ParkingPass not found", ex.getMessage());
    }

    @Test
    void deleteParkingPass_ShouldCallRepositoryDelete() {
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);

        when(parkingPassRepository.findById(1L))
                .thenReturn(Optional.of(pass));

        parkingPassService.deleteParkingPass(1L);

        verify(parkingPassRepository).deleteById(1L);
    }

    @Test
    void getParkingPassesByUser_ShouldReturnList() {
        when(parkingPassRepository.findByIssuedById(1L))
                .thenReturn(List.of(new ParkingPass(), new ParkingPass()));

        List<ParkingPass> result = parkingPassService.getParkingPassesByUser(1L);

        assertEquals(2, result.size());
        verify(parkingPassRepository).findByIssuedById(1L);
    }

    @Test
    void getParkingPassesByZoneId_ShouldReturnList() {
        when(parkingPassRepository.findByZoneId(10L))
                .thenReturn(List.of(new ParkingPass()));

        List<ParkingPass> result = parkingPassService.getParkingPassesByZoneId(10L);

        assertEquals(1, result.size());
        verify(parkingPassRepository).findByZoneId(10L);
    }

    @Test
    void getPermanentReservationsByUser_ShouldReturnList() {
        when(parkingPassRepository.findByIssuedByIdAndIsPermanent(1L, true))
                .thenReturn(List.of(new ParkingPass(), new ParkingPass(), new ParkingPass()));

        List<ParkingPass> result = parkingPassService.getPermanentReservationsByUser(1L);

        assertEquals(3, result.size());
        verify(parkingPassRepository).findByIssuedByIdAndIsPermanent(1L, true);
    }

    @Test
    void getAllPermanentReservations_ShouldReturnList() {
        when(parkingPassRepository.findByIsPermanent(true))
                .thenReturn(List.of(new ParkingPass(), new ParkingPass()));

        List<ParkingPass> result = parkingPassService.getAllPermanentReservations();

        assertEquals(2, result.size());
        verify(parkingPassRepository).findByIsPermanent(true);
    }
}
