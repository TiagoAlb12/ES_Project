package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.ParkingSpaceController;
import es.backend.entity.ParkingSpace;
import es.backend.enums.ParkingStatus;
import es.backend.service.ParkingSpaceService;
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

@WebMvcTest(ParkingSpaceController.class)
@AutoConfigureMockMvc(addFilters = false)
class ParkingSpaceControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ParkingSpaceService parkingSpaceService;

    @Autowired
    private ObjectMapper objectMapper;

    private ParkingSpace space;

    @BeforeEach
    void setup() {
        space = new ParkingSpace();
        space.setId(1L);
        space.setNumber("A1");
        space.setStatus(ParkingStatus.FREE);
    }

    @Test
    void shouldReturnParkingSpaceById() throws Exception {
        when(parkingSpaceService.getParkingSpaceById(1L)).thenReturn(Optional.of(space));

        mockMvc.perform(get("/parkingspace/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value("A1"));
    }

    @Test
    void shouldReturn404IfParkingSpaceNotFound() throws Exception {
        when(parkingSpaceService.getParkingSpaceById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/parkingspace/{id}", 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnAllParkingSpaces() throws Exception {
        when(parkingSpaceService.getAllParkingSpaces()).thenReturn(List.of(new ParkingSpace(), new ParkingSpace()));

        mockMvc.perform(get("/parkingspace"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void shouldUpdateParkingSpaceSuccessfully() throws Exception {
        when(parkingSpaceService.updateParkingSpace(eq(1L), any(ParkingSpace.class))).thenReturn(space);

        mockMvc.perform(put("/parkingspace/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(space)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value("A1"));
    }

    @Test
    void shouldUpdateParkingSpaceStatusSuccessfully() throws Exception {
        space.setStatus(ParkingStatus.OCCUPIED);
        when(parkingSpaceService.updateParkingSpaceStatus(1L, ParkingStatus.OCCUPIED)).thenReturn(space);

        mockMvc.perform(put("/parkingspace/{id}/status", 1L)
                        .content("OCCUPIED")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OCCUPIED"));
    }

    @Test
    void shouldReturnBadRequestForInvalidStatus() throws Exception {
        mockMvc.perform(put("/parkingspace/{id}/status", 1L)
                        .content("INVALID_STATUS")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundWhenUpdatingStatusThrowsRuntimeException() throws Exception {
        when(parkingSpaceService.updateParkingSpaceStatus(eq(1L), any()))
                .thenThrow(new RuntimeException("Not found"));

        mockMvc.perform(put("/parkingspace/{id}/status", 1L)
                        .content("OCCUPIED")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldDeleteParkingSpaceSuccessfully() throws Exception {
        mockMvc.perform(delete("/parkingspace/{id}", 1L))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldReturn404WhenDeleteThrowsException() throws Exception {
        doThrow(new RuntimeException("Not found")).when(parkingSpaceService).deleteParkingSpace(99L);

        mockMvc.perform(delete("/parkingspace/{id}", 99L))
                .andExpect(status().isNotFound());

        verify(parkingSpaceService).deleteParkingSpace(99L);
    }
}
