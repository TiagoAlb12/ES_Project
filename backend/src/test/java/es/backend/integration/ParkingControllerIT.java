package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.ParkingController;
import es.backend.dto.PaymentAuthorizationRequest;
import es.backend.dto.PaymentAuthorizationResponse;
import es.backend.entity.ParkingEntry;
import es.backend.entity.ParkingPass;
import es.backend.entity.ParkingSpace;
import es.backend.entity.ParkingZone;
import es.backend.enums.ParkingStatus;
import es.backend.service.ParkingPassService;
import es.backend.service.ParkingService;
import es.backend.service.ParkingZoneService;
import es.backend.service.PaymentGatewayService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ParkingController.class)
@AutoConfigureMockMvc(addFilters = false)
class ParkingControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ParkingService parkingService;

    @MockBean
    private PaymentGatewayService paymentGatewayService;

    @MockBean
    private ParkingZoneService parkingZoneService;

    @MockBean
    private ParkingPassService parkingPassService;

    @Autowired
    private ObjectMapper objectMapper;

    private ParkingEntry entry;

    @BeforeEach
    void setup() {
        entry = ParkingEntry.builder()
                .id(1L)
                .licensePlate("AA-11-AA")
                .entryTime(LocalDateTime.now().minusHours(2))
                .exitTime(LocalDateTime.now())
                .parkingZoneId(10L)
                .authorizationCode("AUTH123")
                .transactionId("TXN123")
                .captureTransactionId("CAP999")
                .holdAmount(new BigDecimal("5.00"))
                .finalAmount(new BigDecimal("3.50"))
                .status(ParkingEntry.EntryStatus.ACTIVE)
                .cardLast4("1234")
                .build();
    }

    @Test
    void shouldCreateParkingEntrySuccessfully() throws Exception {
        PaymentAuthorizationRequest request = new PaymentAuthorizationRequest();
        request.setLicensePlate("AA-11-AA");
        request.setAmount(new BigDecimal("5.00"));
        request.setCardNumber("1234567812341234");

        PaymentAuthorizationResponse authResponse = new PaymentAuthorizationResponse();
        authResponse.setAuthorizationCode("AUTH123");

        when(paymentGatewayService.authorizePayment(any())).thenReturn(authResponse);
        when(parkingService.createEntry(any(), any())).thenReturn(entry);

        mockMvc.perform(post("/parking/entry")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licensePlate").value("AA-11-AA"))
                .andExpect(jsonPath("$.authorizationCode").value("AUTH123"))
                .andExpect(jsonPath("$.cardLast4").value("1234"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void shouldHandleExceptionWhenCreatingEntry() throws Exception {
        PaymentAuthorizationRequest request = new PaymentAuthorizationRequest();
        request.setLicensePlate("AA-11-AA");

        doThrow(new RuntimeException("Payment failed")).when(paymentGatewayService).authorizePayment(any());

        mockMvc.perform(post("/parking/entry")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Payment failed"));
    }

    // 2️⃣ POST /parking/exit
    @Test
    void shouldProcessExitSuccessfully() throws Exception {
        when(parkingService.processExit(eq("AA-11-AA"), eq(10L))).thenReturn(entry);

        Map<String, Object> request = Map.of(
                "licensePlate", "AA-11-AA",
                "parkingZoneId", 10L
        );

        mockMvc.perform(post("/parking/exit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licensePlate").value("AA-11-AA"))
                .andExpect(jsonPath("$.duration").exists())
                .andExpect(jsonPath("$.amount").value(3.50))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void shouldHandleExceptionWhenProcessingExit() throws Exception {
        doThrow(new RuntimeException("Exit error")).when(parkingService).processExit(eq("AA-11-AA"), eq(10L));

        Map<String, Object> request = Map.of(
                "licensePlate", "AA-11-AA",
                "parkingZoneId", 10L
        );

        mockMvc.perform(post("/parking/exit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Exit error"));
    }

    @Test
    void shouldReturnActiveEntrySuccessfully() throws Exception {
        when(parkingService.getActiveEntry("AA-11-AA")).thenReturn(entry);

        mockMvc.perform(get("/parking/active/{licensePlate}", "AA-11-AA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licensePlate").value("AA-11-AA"))
                .andExpect(jsonPath("$.status").value("ACTIVE")); // ✅ Corrigido
    }

    @Test
    void shouldReturnNotFoundWhenActiveEntryMissing() throws Exception {
        doThrow(new RuntimeException("Not found")).when(parkingService).getActiveEntry("AA-11-AA");

        mockMvc.perform(get("/parking/active/{licensePlate}", "AA-11-AA"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldLookupActiveParkingSuccessfullyWithMatchingPass() throws Exception {
        ParkingZone zone = ParkingZone.builder().id(10L).name("Zone A").build();
        ParkingSpace space = ParkingSpace.builder().id(5L).number("S-5").status(ParkingStatus.OCCUPIED).build();
        ParkingPass pass = ParkingPass.builder()
                .id(20L)
                .space(space)
                .validFrom(entry.getEntryTime().minusMinutes(2))
                .build();

        when(parkingService.getActiveEntryByPlateAndCard("AA11AA", "1234")).thenReturn(entry);
        when(parkingZoneService.getParkingZoneById(10L)).thenReturn(Optional.of(zone));
        when(parkingPassService.getParkingPassesByZoneId(10L)).thenReturn(List.of(pass));

        Map<String, String> request = Map.of(
                "licensePlate", "AA-11-AA",
                "cardLast4", "1234"
        );

        mockMvc.perform(post("/parking/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licensePlate").value("AA-11-AA"))
                .andExpect(jsonPath("$.passId").value(20))
                .andExpect(jsonPath("$.spaceId").value(5))
                .andExpect(jsonPath("$.spaceNumber").value("S-5"));
    }

    @Test
    void shouldReturnOkWhenNoMatchingPassFound() throws Exception {
        ParkingZone zone = ParkingZone.builder().id(10L).build();
        when(parkingService.getActiveEntryByPlateAndCard(anyString(), anyString())).thenReturn(entry);
        when(parkingZoneService.getParkingZoneById(10L)).thenReturn(Optional.of(zone));
        when(parkingPassService.getParkingPassesByZoneId(10L)).thenReturn(List.of()); // no passes

        Map<String, String> request = Map.of(
                "licensePlate", "AA-11-AA",
                "cardLast4", "1234"
        );

        mockMvc.perform(post("/parking/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licensePlate").value("AA-11-AA"));
    }

    @Test
    void shouldHandleExceptionInsideInnerTryOfLookup() throws Exception {
        when(parkingService.getActiveEntryByPlateAndCard(anyString(), anyString())).thenReturn(entry);
        doThrow(new RuntimeException("Zone fetch failed")).when(parkingZoneService).getParkingZoneById(anyLong());

        Map<String, String> request = Map.of(
                "licensePlate", "AA-11-AA",
                "cardLast4", "1234"
        );

        mockMvc.perform(post("/parking/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licensePlate").value("AA-11-AA"));
    }

    @Test
    void shouldReturn404WhenNoActiveParkingFound() throws Exception {
        doThrow(new RuntimeException("Not found"))
                .when(parkingService).getActiveEntryByPlateAndCard(anyString(), anyString());

        Map<String, String> request = Map.of(
                "licensePlate", "AA-11-AA",
                "cardLast4", "1234"
        );

        mockMvc.perform(post("/parking/lookup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("No active parking found or invalid credentials"));
    }
}
