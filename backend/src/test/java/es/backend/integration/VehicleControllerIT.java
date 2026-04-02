package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.VehicleController;
import es.backend.entity.User;
import es.backend.entity.Vehicle;
import es.backend.repositories.UserRepository;
import es.backend.service.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(VehicleController.class)
@AutoConfigureMockMvc(addFilters = false)
class VehicleControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private VehicleService vehicleService;

    @MockBean
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Vehicle vehicle;
    private User user;

    @BeforeEach
    void setup() {
        user = new User();
        user.setId(1L);
        user.setName("Test Owner");

        vehicle = Vehicle.builder()
                .id(1L)
                .make("Toyota")
                .model("Corolla")
                .licensePlate("AA-11-BB")
                .color("Blue")
                .owner(user)
                .images(List.of("/uploads/vehicles/img1.png"))
                .build();
    }

    @Test
    void shouldCreateVehicleSuccessfully() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(vehicleService.createVehicle(any(Vehicle.class))).thenReturn(vehicle);

        MockMultipartFile image = new MockMultipartFile(
                "images", "car.png", MediaType.IMAGE_PNG_VALUE, "fake".getBytes());

        try (MockedStatic<Files> mocked = mockStatic(Files.class)) {
            mocked.when(() ->
                    Files.copy(
                            any(java.io.InputStream.class),
                            any(java.nio.file.Path.class),
                            any(java.nio.file.CopyOption[].class)
                    )
            ).thenReturn(123L);

            mockMvc.perform(multipart("/vehicles")
                            .file(image)
                            .param("make", "Toyota")
                            .param("model", "Corolla")
                            .param("licensePlate", "AA-11-BB")
                            .param("color", "Blue")
                            .param("ownerId", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.make").value("Toyota"))
                    .andExpect(jsonPath("$.licensePlate").value("AA-11-BB"));
        }
    }

    @Test
    void shouldReturnBadRequestWhenOwnerNotFound() throws Exception {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(multipart("/vehicles")
                        .param("make", "Toyota")
                        .param("model", "Corolla")
                        .param("licensePlate", "AA-11-BB")
                        .param("ownerId", "99"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Owner not found"));
    }

    @Test
    void shouldReturnInternalServerErrorWhenIOExceptionOccurs() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        MockMultipartFile image = new MockMultipartFile(
                "images", "car.png", MediaType.IMAGE_PNG_VALUE, "fake".getBytes());

        try (MockedStatic<Files> mockedFiles = mockStatic(Files.class)) {
            mockedFiles.when(() ->
                    Files.copy(
                            any(java.io.InputStream.class),
                            any(java.nio.file.Path.class),
                            (java.nio.file.CopyOption[]) any()
                    )
            ).thenThrow(new IOException("Disk error"));

            mockMvc.perform(multipart("/vehicles")
                            .file(image)
                            .param("make", "Toyota")
                            .param("model", "Corolla")
                            .param("licensePlate", "AA-11-BB")
                            .param("ownerId", "1"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("Error saving images")));
        }
    }

    @Test
    void shouldReturnAllVehicles() throws Exception {
        when(vehicleService.getAllVehicles()).thenReturn(List.of(vehicle, new Vehicle()));

        mockMvc.perform(get("/vehicles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void shouldReturnVehicleById() throws Exception {
        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));

        mockMvc.perform(get("/vehicles/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.make").value("Toyota"));
    }

    @Test
    void shouldReturn404WhenVehicleNotFound() throws Exception {
        when(vehicleService.getVehicleById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/vehicles/{id}", 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnVehiclesByUserId() throws Exception {
        when(vehicleService.getVehiclesByUserId(1L)).thenReturn(List.of(vehicle));

        mockMvc.perform(get("/vehicles/user/{userId}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void shouldUpdateVehicleSuccessfully() throws Exception {
        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(vehicleService.createVehicle(any(Vehicle.class))).thenReturn(vehicle);

        MockMultipartFile image = new MockMultipartFile(
                "images", "new.png", MediaType.IMAGE_PNG_VALUE, "data".getBytes());

        try (MockedStatic<Files> mocked = mockStatic(Files.class)) {
            mocked.when(() ->
                    Files.copy(
                            any(java.io.InputStream.class),
                            any(java.nio.file.Path.class),
                            any(java.nio.file.CopyOption[].class)
                    )
            ).thenReturn(456L);

            mockMvc.perform(multipart("/vehicles/{id}", 1L)
                            .file(image)
                            .param("make", "Toyota")
                            .param("model", "Yaris")
                            .param("licensePlate", "AA-22-BB")
                            .param("color", "Blue")
                            .with(req -> { req.setMethod("PUT"); return req; }))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.color").value("Blue"));
        }
    }

    @Test
    void shouldReturnInternalServerErrorWhenUpdatingNonexistentVehicle() throws Exception {
        when(vehicleService.getVehicleById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(multipart("/vehicles/{id}", 99L)
                        .with(req -> { req.setMethod("PUT"); return req; })
                        .param("make", "Ford")
                        .param("model", "Focus")
                        .param("licensePlate", "XX-00-YY"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Error updating vehicle")));
    }

    @Test
    void shouldDeleteVehicleSuccessfully() throws Exception {
        mockMvc.perform(delete("/vehicles/{id}", 1L))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldReturn404WhenDeletingNonexistentVehicle() throws Exception {
        doThrow(new RuntimeException("Not found")).when(vehicleService).deleteVehicle(99L);

        mockMvc.perform(delete("/vehicles/{id}", 99L))
                .andExpect(status().isNotFound());

        verify(vehicleService).deleteVehicle(99L);
    }
}
