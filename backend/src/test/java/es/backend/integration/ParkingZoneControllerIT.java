package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.ParkingZoneController;
import es.backend.entity.ParkingZone;
import es.backend.service.ParkingZoneService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ParkingZoneController.class)
@AutoConfigureMockMvc(addFilters = false)
class ParkingZoneControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ParkingZoneService parkingZoneService;

    @Autowired
    private ObjectMapper objectMapper;

    private ParkingZone zone;

    @BeforeEach
    void setup() {
        zone = new ParkingZone();
        zone.setId(1L);
        zone.setName("Zone A");
        zone.setCapacity(50);
    }

    @Test
    void shouldCreateParkingZoneSuccessfully() throws Exception {
        when(parkingZoneService.createParkingZone(any(ParkingZone.class))).thenReturn(zone);

        mockMvc.perform(post("/parkingzone")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zone A"))
                .andExpect(jsonPath("$.capacity").value(50));
    }

    @Test
    void shouldReturnParkingZoneById() throws Exception {
        when(parkingZoneService.getParkingZoneById(1L)).thenReturn(Optional.of(zone));

        mockMvc.perform(get("/parkingzone/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zone A"));
    }

    @Test
    void shouldReturn404IfParkingZoneNotFound() throws Exception {
        when(parkingZoneService.getParkingZoneById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/parkingzone/{id}", 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnAllParkingZones() throws Exception {
        when(parkingZoneService.getAllParkingZones()).thenReturn(List.of(new ParkingZone(), new ParkingZone()));

        mockMvc.perform(get("/parkingzone"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void shouldUpdateParkingZoneSuccessfully() throws Exception {
        when(parkingZoneService.updateParkingZone(eq(1L), any(ParkingZone.class))).thenReturn(zone);

        mockMvc.perform(put("/parkingzone/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zone A"));
    }

    @Test
    void shouldReturn404WhenUpdateThrowsException() throws Exception {
        when(parkingZoneService.updateParkingZone(eq(99L), any(ParkingZone.class)))
                .thenThrow(new RuntimeException("Zone not found"));

        mockMvc.perform(put("/parkingzone/{id}", 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zone)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldDeleteParkingZoneSuccessfully() throws Exception {
        mockMvc.perform(delete("/parkingzone/{id}", 1L))
                .andExpect(status().isNoContent());

        verify(parkingZoneService).deleteParkingZone(1L);
    }

    @Test
    void shouldReturn404WhenDeleteThrowsException() throws Exception {
        doThrow(new RuntimeException("Not found")).when(parkingZoneService).deleteParkingZone(99L);

        mockMvc.perform(delete("/parkingzone/{id}", 99L))
                .andExpect(status().isNotFound());

        verify(parkingZoneService).deleteParkingZone(99L);
    }

    @Test
    void shouldToggleParkingSpaceAvailabilitySuccessfully() throws Exception {
        when(parkingZoneService.toggleSpaceAvailability(1L, 5)).thenReturn(zone);

        mockMvc.perform(put("/parkingzone/{zoneId}/toggle/{spaceNumber}", 1L, 5))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zone A"));
    }

    @Test
    void shouldReturn404WhenToggleThrowsException() throws Exception {
        when(parkingZoneService.toggleSpaceAvailability(1L, 99))
                .thenThrow(new RuntimeException("Not found"));

        mockMvc.perform(put("/parkingzone/{zoneId}/toggle/{spaceNumber}", 1L, 99))
                .andExpect(status().isNotFound());
    }
}
