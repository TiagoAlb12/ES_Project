package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.GateController;
import es.backend.entity.GateLog;
import es.backend.enums.ActionType;
import es.backend.service.GateLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GateController.class)
@AutoConfigureMockMvc
class GateControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GateLogService gateLogService;

    @Autowired
    private ObjectMapper objectMapper;

    private String userEmail;
    private GateLog log;

    @BeforeEach
    void setup() {
        userEmail = "admin@gmail.com";

        log = new GateLog();
        log.setId(1L);
        log.setLicensePlate("AA11BB");
        log.setActionType(ActionType.ENTRY_AUTO);
        log.setTimestamp(LocalDateTime.now());
    }

    // Helper method for JWT with email
    private org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor jwtWithRole(String role) {
        return jwt().jwt(j -> {
            j.subject(userEmail);
            j.claim("email", userEmail);
        }).authorities(() -> "ROLE_" + role);
    }

    // ---------- TESTES PARA /manual-open ----------

    @Test
    void shouldManuallyOpenGateSuccessfully() throws Exception {
        Map<String, Object> request = Map.of("parkingZoneId", 5L, "reason", "Emergency");

        when(gateLogService.logManualOpen(5L, userEmail, "Emergency")).thenReturn(log);

        mockMvc.perform(post("/gate/manual-open")
                        .with(jwtWithRole("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Gate opened manually"))
                .andExpect(jsonPath("$.log.id").value(1));
    }

    @Test
    void shouldReturnBadRequestWhenManualOpenFails() throws Exception {
        Map<String, Object> request = Map.of("parkingZoneId", "invalid");

        mockMvc.perform(post("/gate/manual-open")
                        .with(jwtWithRole("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").exists());
    }

    // ---------- TESTES PARA /logs ----------

    @Test
    void shouldReturnGateLogsSuccessfully() throws Exception {
        Page<GateLog> page = new PageImpl<>(List.of(log), PageRequest.of(0, 20), 1);

        when(gateLogService.getGateLogs(any(), any(), any(), any(), any(), any()))
                .thenReturn(page);

        mockMvc.perform(get("/gate/logs")
                        .with(jwtWithRole("ADMIN"))
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void shouldReturnFilteredLogsSuccessfully() throws Exception {
        Page<GateLog> page = new PageImpl<>(List.of(log), PageRequest.of(0, 10), 1);

        when(gateLogService.getGateLogs(eq(1L), eq(ActionType.ENTRY_AUTO), any(), any(), eq("AA11BB"), any()))
                .thenReturn(page);

        mockMvc.perform(get("/gate/logs")
                        .with(jwtWithRole("ADMIN"))
                        .param("parkingZoneId", "1")
                        .param("actionType", "ENTRY_AUTO")
                        .param("licensePlate", "AA11BB"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].licensePlate").value("AA11BB"));
    }

    @Test
    void shouldReturnBadRequestWhenGateLogsThrowsException() throws Exception {
        when(gateLogService.getGateLogs(any(), any(), any(), any(), any(), any()))
                .thenThrow(new RuntimeException("Database error"));

        mockMvc.perform(get("/gate/logs")
                        .with(jwtWithRole("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Database error"));
    }

    // ---------- TESTES PARA /enabled ----------

    @Test
    void shouldReturnGateFeatureEnabledStatus() throws Exception {
        mockMvc.perform(get("/gate/enabled")
                        .with(jwtWithRole("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feature").value("gate"))
                .andExpect(jsonPath("$.enabled").value(true));
    }

    // ---------- TESTES PARA SECURITY ROLES ----------

    @Test
    void shouldAllowSecurityRoleForManualOpen() throws Exception {
        Map<String, Object> request = Map.of("parkingZoneId", 5L, "reason", "Emergency");

        when(gateLogService.logManualOpen(5L, userEmail, "Emergency")).thenReturn(log);

        mockMvc.perform(post("/gate/manual-open")
                        .with(jwtWithRole("SECURITY"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void shouldAllowSecurityRoleForLogs() throws Exception {
        Page<GateLog> page = new PageImpl<>(List.of(log), PageRequest.of(0, 20), 1);

        when(gateLogService.getGateLogs(any(), any(), any(), any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/gate/logs")
                        .with(jwtWithRole("SECURITY")))
                .andExpect(status().isOk());
    }

    @Test
    void shouldAllowSecurityRoleForEnabledEndpoint() throws Exception {
        mockMvc.perform(get("/gate/enabled")
                        .with(jwtWithRole("SECURITY")))
                .andExpect(status().isOk());
    }
}
