package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.ParkingPassController;
import es.backend.dto.PermanentParkingPassRequest;
import es.backend.entity.*;
import es.backend.enums.ParkingStatus;
import es.backend.enums.SubscriptionPlan;
import es.backend.repositories.ParkingPassRepository;
import es.backend.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ParkingPassController.class)
@AutoConfigureMockMvc
class ParkingPassControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean private ParkingPassService parkingPassService;
    @MockBean private VehicleService vehicleService;
    @MockBean private ParkingZoneService parkingZoneService;
    @MockBean private ParkingSpaceService parkingSpaceService;
    @MockBean private UserService userService;
    @MockBean private SubscriptionService subscriptionService;
    @MockBean private GateLogService gateLogService;
    @MockBean private ParkingPassRepository parkingPassRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Vehicle vehicle;
    private ParkingZone zone;
    private ParkingSpace space;
    private User user;
    private String userEmail;

    @BeforeEach
    void setup() {
        userEmail = "admin@gmail.com";

        user = new User();
        user.setId(10L);
        user.setEmail(userEmail);
        user.setName("John Doe");

        Subscription sub = new Subscription();
        sub.setId(100L);
        sub.setIsActive(true);
        sub.setPlan(SubscriptionPlan.PREMIUM);
        user.setSubscription(sub);

        vehicle = new Vehicle();
        vehicle.setId(1L);
        vehicle.setLicensePlate("AA-11-BB");
        vehicle.setOwner(user);

        zone = new ParkingZone();
        zone.setId(2L);
        zone.setName("Zone A");

        space = new ParkingSpace();
        space.setId(3L);
        space.setNumber("A-01");
        space.setStatus(ParkingStatus.FREE);
    }

    // ---------- BASIC CRUD ----------

    @Test
    void shouldReturnAllParkingPassesForUser() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(parkingPassService.getParkingPassesByUser(user.getId())).thenReturn(List.of(new ParkingPass(), new ParkingPass()));

        mockMvc.perform(get("/parkingpass")
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void shouldReturnParkingPassByIdSuccessfully() throws Exception {
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);
        pass.setIssuedBy(user);

        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(pass));

        mockMvc.perform(get("/parkingpass/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void shouldReturn403WhenPassBelongsToDifferentUser() throws Exception {
        User anotherUser = new User();
        anotherUser.setId(99L);
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);
        pass.setIssuedBy(anotherUser);

        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(pass));

        mockMvc.perform(get("/parkingpass/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturn404WhenParkingPassNotFound() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(parkingPassService.getParkingPassById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/parkingpass/{id}", 99L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }

    // ---------- PERMANENT PASSES ----------

    @Test
    void shouldCreatePermanentParkingPassSuccessfully() throws Exception {
        PermanentParkingPassRequest req = new PermanentParkingPassRequest();
        req.setVehicleId(1L); req.setZoneId(2L); req.setSpaceId(3L);

    
        
        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(parkingZoneService.getParkingZoneById(2L)).thenReturn(Optional.of(zone));
        when(parkingSpaceService.getParkingSpaceById(3L)).thenReturn(Optional.of(space));
        when(subscriptionService.hasActiveSubscription(any())).thenReturn(true);
        when(parkingPassService.createParkingPass(any())).thenReturn(new ParkingPass());

        when(parkingPassRepository.findBySpaceIdAndIsPermanent(3L, true))
                .thenReturn(Collections.emptyList());

        when(parkingPassRepository.findBySpaceIdAndReservationDateGreaterThanEqual(eq(3L), any()))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(post("/parkingpass/permanent")
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    

    @Test
    void shouldReturnAllPermanentReservationsForUser() throws Exception {
      
        when(parkingPassService.getPermanentReservationsByUser(user.getId())).thenReturn(List.of(new ParkingPass()));

        mockMvc.perform(get("/parkingpass/user/{userId}/permanent", user.getId())
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    void shouldCancelPermanentReservationSuccessfully() throws Exception {
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);
        pass.setIsPermanent(true);
        pass.setIssuedBy(user);
        pass.setSpace(space);

        
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(pass));

        mockMvc.perform(delete("/parkingpass/permanent/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        verify(parkingSpaceService).updateParkingSpaceStatus(3L, ParkingStatus.FREE);
    
    }

    @Test
    void shouldReturn404WhenCancellingNonexistentPermanentReservation() throws Exception {
      
        
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/parkingpass/permanent/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }

    // ---------- UNREGISTERED PASSES ----------

    @Test
    void shouldCreateUnregisteredParkingPassSuccessfully() throws Exception {
        ParkingPassController.UnregisteredParkingRequest req = new ParkingPassController.UnregisteredParkingRequest();
        req.setLicensePlate("AA11BB");

        zone.setSpaces(List.of(space));
        when(parkingZoneService.getParkingZoneById(2L)).thenReturn(Optional.of(zone));
        when(parkingPassService.createParkingPass(any())).thenReturn(new ParkingPass());

        mockMvc.perform(post("/parkingpass/unregistered/zone/{zoneId}", 2L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zoneId").value(2))
                .andExpect(jsonPath("$.licensePlate").value("AA11BB"));

        verify(gateLogService).logEntryOpen(eq(2L), eq("AA11BB"), isNull());
        verify(gateLogService).logEntryClose(eq(2L), eq("AA11BB"), isNull());
    }

    @Test
    void shouldReturn409WhenNoFreeSpacesInZone() throws Exception {
        ParkingPassController.UnregisteredParkingRequest req = new ParkingPassController.UnregisteredParkingRequest();
        req.setLicensePlate("AA11BB");

        ParkingSpace occupied = new ParkingSpace();
        occupied.setStatus(ParkingStatus.OCCUPIED);
        zone.setSpaces(List.of(occupied));
        when(parkingZoneService.getParkingZoneById(2L)).thenReturn(Optional.of(zone));

        mockMvc.perform(post("/parkingpass/unregistered/zone/{zoneId}", 2L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldDeleteUnregisteredParkingPassSuccessfully() throws Exception {
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);
        pass.setIssuedBy(null);
        pass.setZone(zone);
        pass.setSpace(space);

        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(pass));
        when(parkingSpaceService.updateParkingSpaceStatus(anyLong(), any())).thenReturn(space);

        mockMvc.perform(delete("/parkingpass/unregistered/{id}?licensePlate=AA11BB", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isNoContent());

        verify(parkingPassService).deleteParkingPass(1L);
        verify(gateLogService).logExitOpen(eq(zone.getId()), eq("AA11BB"), isNull());
        verify(gateLogService).logExitClose(eq(zone.getId()), eq("AA11BB"), isNull());
        verify(parkingSpaceService).updateParkingSpaceStatus(space.getId(), ParkingStatus.FREE);
    }

    @Test
    void shouldReturn403WhenDeletingRegisteredParkingPass() throws Exception {
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);
        pass.setIssuedBy(user);
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(pass));

        mockMvc.perform(delete("/parkingpass/unregistered/{id}", 1L))
                .andExpect(status().isForbidden());
    }

   

    @Test
    void shouldReturn404WhenVehicleZoneOrSpaceNotFound() throws Exception {
        PermanentParkingPassRequest req = new PermanentParkingPassRequest();
        req.setVehicleId(1L); req.setZoneId(2L); req.setSpaceId(3L);

       
        
        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.empty()); // vehicle not found

        mockMvc.perform(post("/parkingpass/permanent")
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn409WhenSpaceNotFree() throws Exception {
        PermanentParkingPassRequest req = new PermanentParkingPassRequest();
        req.setVehicleId(1L);
        req.setZoneId(2L);
        req.setSpaceId(3L);

        space.setStatus(ParkingStatus.OCCUPIED);

        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(subscriptionService.hasActiveSubscription(user.getId())).thenReturn(true);

        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(parkingZoneService.getParkingZoneById(2L)).thenReturn(Optional.of(zone));
        when(parkingSpaceService.getParkingSpaceById(3L)).thenReturn(Optional.of(space));

        mockMvc.perform(post("/parkingpass/permanent")
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldReturn400WhenUserWithoutPremiumSubscription() throws Exception {
        PermanentParkingPassRequest req = new PermanentParkingPassRequest();
        req.setVehicleId(1L); req.setZoneId(2L); req.setSpaceId(3L);
        user.getSubscription().setPlan(SubscriptionPlan.BASIC);

       
        
        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(parkingZoneService.getParkingZoneById(2L)).thenReturn(Optional.of(zone));
        when(parkingSpaceService.getParkingSpaceById(3L)).thenReturn(Optional.of(space));
        when(subscriptionService.hasActiveSubscription(user.getId())).thenReturn(false);

        mockMvc.perform(post("/parkingpass/permanent")
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnAllPermanentReservations() throws Exception {
        
        
        when(parkingPassService.getAllPermanentReservations()).thenReturn(List.of(new ParkingPass()));

        mockMvc.perform(get("/parkingpass/permanent")
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

   

    @Test
    void shouldReturn404WhenCancellingNonPermanentReservation() throws Exception {
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);
        pass.setIsPermanent(false);
        
     
        
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(pass));

        mockMvc.perform(delete("/parkingpass/permanent/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldUpdateParkingPassSuccessfully() throws Exception {
        ParkingPass existing = new ParkingPass();
        existing.setId(1L);
        existing.setIssuedBy(user);

        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(existing));
        when(parkingPassService.updateParkingPass(eq(1L), any())).thenReturn(existing);

        mockMvc.perform(put("/parkingpass/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(existing)))
                .andExpect(status().isOk());
    }

    @Test
    void shouldReturn403WhenUpdatingPassOfDifferentUser() throws Exception {
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);
        User another = new User();
        another.setId(99L);
        pass.setIssuedBy(another);

        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(pass));

        mockMvc.perform(put("/parkingpass/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pass)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldCreateParkingPassWithSpaceSuccessfully() throws Exception {
        ParkingPass pass = new ParkingPass();
        pass.setValidFrom(LocalDateTime.now().plusDays(1));

        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(parkingZoneService.getParkingZoneById(2L)).thenReturn(Optional.of(zone));
        when(parkingSpaceService.getParkingSpaceById(3L)).thenReturn(Optional.of(space));
        when(parkingPassService.createParkingPass(any())).thenReturn(pass);

        mockMvc.perform(post("/parkingpass/vehicle/{vehicleId}/zone/{zoneId}/space/{spaceId}", 1L, 2L, 3L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pass)))
                .andExpect(status().isOk());
    }

    @Test
    void shouldReturn409WhenCreatingPassWithOccupiedSpace() throws Exception {
        space.setStatus(ParkingStatus.OCCUPIED);
        ParkingPass pass = new ParkingPass();
        pass.setValidFrom(LocalDateTime.now().plusDays(1));

        when(vehicleService.getVehicleById(1L)).thenReturn(Optional.of(vehicle));
        when(parkingZoneService.getParkingZoneById(2L)).thenReturn(Optional.of(zone));
        when(parkingSpaceService.getParkingSpaceById(3L)).thenReturn(Optional.of(space));
        when(parkingPassService.createParkingPass(any())).thenReturn(new ParkingPass());

        mockMvc.perform(post("/parkingpass/vehicle/{vehicleId}/zone/{zoneId}/space/{spaceId}", 1L, 2L, 3L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pass)))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldReturnParkingPassesByZone() throws Exception {
        when(parkingPassService.getParkingPassesByZoneId(2L)).thenReturn(List.of(new ParkingPass()));

        mockMvc.perform(get("/parkingpass/zone/{zoneId}", 2L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

  
    @Test
    void shouldDeleteParkingPassSuccessfully() throws Exception {
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);
        pass.setIssuedBy(user);
        pass.setSpace(space);
        pass.setZone(zone);
        pass.setVehicle(vehicle);

        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(pass));

        mockMvc.perform(delete("/parkingpass/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isNoContent());

        verify(parkingPassService).deleteParkingPass(1L);
        verify(parkingSpaceService).updateParkingSpaceStatus(eq(space.getId()), eq(ParkingStatus.FREE));
        verify(gateLogService).logExitOpen(eq(zone.getId()), eq(vehicle.getLicensePlate()), eq(user.getEmail()));
        verify(gateLogService).logExitClose(eq(zone.getId()), eq(vehicle.getLicensePlate()), eq(user.getEmail()));
    }

    @Test
    void shouldReturn403WhenDeletingPassOfDifferentUser() throws Exception {
        ParkingPass pass = new ParkingPass();
        pass.setId(1L);
        User another = new User();
        another.setId(999L);
        pass.setIssuedBy(another);

        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.of(pass));

        mockMvc.perform(delete("/parkingpass/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturn404WhenDeletingPassNotFound() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenReturn(user);
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/parkingpass/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn404WhenExceptionThrownInDeleteParkingPass() throws Exception {
        when(userService.syncUserFromKeycloak(any())).thenThrow(new RuntimeException("test error"));

        mockMvc.perform(delete("/parkingpass/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn404WhenDeletingUnregisteredNotFound() throws Exception {
        when(parkingPassService.getParkingPassById(1L)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/parkingpass/unregistered/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn500WhenExceptionDeletingUnregistered() throws Exception {
        when(parkingPassService.getParkingPassById(anyLong())).thenThrow(new RuntimeException("Boom"));

        mockMvc.perform(delete("/parkingpass/unregistered/{id}", 1L)
                        .with(jwt().jwt(j -> j.claim("email", userEmail)).authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isInternalServerError());
    }
}