package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.AccessControlController;
import es.backend.entity.AccessControl;
import es.backend.entity.Vehicle;
import es.backend.enums.EventType;
import es.backend.service.AccessControlService;
import es.backend.service.UserService;
import es.backend.service.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AccessControlController.class)
@AutoConfigureMockMvc(addFilters = false)
class AccessControlControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AccessControlService accessControlService;

    @MockBean
    private VehicleService vehicleService;

    @MockBean
    private UserService userService;

    @Autowired
    private ObjectMapper objectMapper;

    private Vehicle vehicle;

    @BeforeEach
    void setup() {
        vehicle = new Vehicle();
        vehicle.setId(1L);
        vehicle.setLicensePlate("AA-11-BB");
    }

    @Test
    void shouldCreateEntrySuccessfully() throws Exception {
        AccessControl accessControl = AccessControl.builder()
                .id(1L)
                .vehicle(vehicle)
                .eventType(EventType.ENTRY)
                .timestamp(LocalDateTime.now())
                .build();

        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(accessControlService.getLastAccessByVehicle(1L)).thenReturn(Optional.empty());
        when(accessControlService.createAccessControl(any(AccessControl.class))).thenReturn(accessControl);

        mockMvc.perform(post("/accesscontrol/vehicle/{id}", 1L)
                        .param("eventType", "ENTRY")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicle.licensePlate").value("AA-11-BB"))
                .andExpect(jsonPath("$.eventType").value("ENTRY"));
    }

    @Test
    void shouldCreateEntryWithValidatorSuccessfully() throws Exception {
        AccessControl accessControl = AccessControl.builder()
                .id(1L)
                .vehicle(vehicle)
                .eventType(EventType.ENTRY)
                .timestamp(LocalDateTime.now())
                .build();

        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(accessControlService.getLastAccessByVehicle(1L)).thenReturn(Optional.empty());
        when(accessControlService.createAccessControl(any(AccessControl.class))).thenReturn(accessControl);
        when(userService.getUserById(10L)).thenReturn(Optional.of(new es.backend.entity.User()));

        mockMvc.perform(post("/accesscontrol/vehicle/{id}", 1L)
                        .param("eventType", "ENTRY")
                        .param("validatorId", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventType").value("ENTRY"));
    }

    @Test
    void shouldReturnBadRequestWhenVehicleNotFound() throws Exception {
        when(vehicleService.getVehicleById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/accesscontrol/vehicle/{id}", 99L)
                        .param("eventType", "ENTRY"))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Vehicle not found."));
    }

    @Test
    void shouldReturnBadRequestWhenExitWithoutEntry() throws Exception {
        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(accessControlService.getLastAccessByVehicle(1L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/accesscontrol/vehicle/{id}", 1L)
                        .param("eventType", "EXIT"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid operation: cannot EXIT without a prior ENTRY record."));
    }

    @Test
    void shouldReturnBadRequestWhenVehicleAlreadyInsideAndTriesToEnterAgain() throws Exception {
        AccessControl lastEntry = AccessControl.builder()
                .id(1L)
                .vehicle(vehicle)
                .eventType(EventType.ENTRY)
                .timestamp(LocalDateTime.now())
                .build();

        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(accessControlService.getLastAccessByVehicle(1L)).thenReturn(Optional.of(lastEntry));

        mockMvc.perform(post("/accesscontrol/vehicle/{id}", 1L)
                        .param("eventType", "ENTRY"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid operation: vehicle already inside (cannot ENTRY again)."));
    }

    @Test
    void shouldReturnBadRequestWhenVehicleAlreadyOutsideAndTriesToExitAgain() throws Exception {
        AccessControl lastExit = AccessControl.builder()
                .id(1L)
                .vehicle(vehicle)
                .eventType(EventType.EXIT)
                .timestamp(LocalDateTime.now())
                .build();

        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(accessControlService.getLastAccessByVehicle(1L)).thenReturn(Optional.of(lastExit));

        mockMvc.perform(post("/accesscontrol/vehicle/{id}", 1L)
                        .param("eventType", "EXIT"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Invalid operation: vehicle already outside (cannot EXIT again)."));
    }

    @Test
    void shouldReturnAllAccessRecords() throws Exception {
        when(accessControlService.getAllAccessControls()).thenReturn(List.of(new AccessControl(), new AccessControl()));

        mockMvc.perform(get("/accesscontrol"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void shouldReturnAccessControlById() throws Exception {
        AccessControl accessControl = AccessControl.builder()
                .id(1L)
                .vehicle(vehicle)
                .eventType(EventType.ENTRY)
                .timestamp(LocalDateTime.now())
                .build();

        when(accessControlService.getAccessControlById(1L)).thenReturn(Optional.of(accessControl));

        mockMvc.perform(get("/accesscontrol/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventType").value("ENTRY"));
    }

    @Test
    void shouldReturn404IfAccessControlNotFound() throws Exception {
        when(accessControlService.getAccessControlById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/accesscontrol/{id}", 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnAccessControlsByVehicle() throws Exception {
        when(accessControlService.getAccessControlsByVehicle(1L))
                .thenReturn(List.of(new AccessControl(), new AccessControl()));

        mockMvc.perform(get("/accesscontrol/vehicle/{vehicleId}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void shouldUpdateAccessControlSuccessfully() throws Exception {
        AccessControl updated = AccessControl.builder()
                .id(1L)
                .vehicle(vehicle)
                .eventType(EventType.EXIT)
                .timestamp(LocalDateTime.now())
                .build();

        when(accessControlService.updateAccessControl(eq(1L), any(AccessControl.class)))
                .thenReturn(updated);

        mockMvc.perform(put("/accesscontrol/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updated)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventType").value("EXIT"));
    }

    @Test
    void shouldReturn404WhenUpdatingNonexistentAccessControl() throws Exception {
        when(accessControlService.updateAccessControl(eq(99L), any(AccessControl.class)))
                .thenThrow(new RuntimeException("AccessControl not found"));

        mockMvc.perform(put("/accesscontrol/{id}", 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AccessControl())))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldDeleteAccessControlSuccessfully() throws Exception {
        mockMvc.perform(delete("/accesscontrol/{id}", 1L))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldReturn404WhenDeletingNonexistentAccessControl() throws Exception {
        doThrow(new RuntimeException("Not found")).when(accessControlService).deleteAccessControl(99L);

        mockMvc.perform(delete("/accesscontrol/{id}", 99L))
                .andExpect(status().isNotFound());

        verify(accessControlService).deleteAccessControl(99L);
    }

    @Test
    void shouldHandleUnexpectedExceptionOnUpdate() throws Exception {
        when(accessControlService.updateAccessControl(eq(5L), any(AccessControl.class)))
                .thenThrow(new RuntimeException("Unexpected failure"));

        mockMvc.perform(put("/accesscontrol/{id}", 5L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AccessControl())))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldHandleUnexpectedExceptionOnDelete() throws Exception {
        doThrow(new RuntimeException("Unexpected")).when(accessControlService).deleteAccessControl(5L);

        mockMvc.perform(delete("/accesscontrol/{id}", 5L))
                .andExpect(status().isNotFound());

        verify(accessControlService).deleteAccessControl(5L);
    }

    @Test
    void shouldReturnEmptyListWhenNoAccessRecordsFound() throws Exception {
        when(accessControlService.getAccessControlsByVehicle(2L))
                .thenReturn(List.of());

        mockMvc.perform(get("/accesscontrol/vehicle/{vehicleId}", 2L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
