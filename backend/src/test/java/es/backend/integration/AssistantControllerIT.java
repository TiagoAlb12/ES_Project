package es.backend.integration;

import es.backend.configs.SecurityConfig;
import es.backend.controller.AssistantController;
import es.backend.dto.AssistantRequest;
import es.backend.service.AssistantService;
import es.backend.service.FeatureFlagService;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AssistantController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import(SecurityConfig.class)
@EnableMethodSecurity
class AssistantControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AssistantService assistantService;

    @MockBean
    private FeatureFlagService featureFlagService;

    @Autowired
    private ObjectMapper objectMapper;

    private final String userEmail = "admin@gmail.com";

    // ------------------------------------------------------------
    // POST /assistant/message
    // ------------------------------------------------------------

    @Test
    void shouldReturnAssistantReply_WhenFeatureIsEnabled() throws Exception {
        AssistantRequest req = new AssistantRequest();
        req.setMessage("Hello!");

        when(featureFlagService.isFeatureEnabledForUser("chat", userEmail)).thenReturn(true);
        when(assistantService.getAssistantReply("Hello!")).thenReturn("Hi!");

        mockMvc.perform(post("/assistant/message")
                        .with(jwt().jwt(j -> j.claim("email", userEmail)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Hi!"));
    }

    @Test
    void shouldReturn403_WhenFeatureIsDisabled() throws Exception {
        AssistantRequest req = new AssistantRequest();
        req.setMessage("Test!");

        when(featureFlagService.isFeatureEnabledForUser("chat", userEmail)).thenReturn(false);

        mockMvc.perform(post("/assistant/message")
                        .with(jwt().jwt(j -> j.claim("email", userEmail)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.enabled").value(false));
    }

    @Test
    void shouldReturn500_WhenAssistantServiceThrowsError() throws Exception {
        AssistantRequest req = new AssistantRequest();
        req.setMessage("Test!");

        when(featureFlagService.isFeatureEnabledForUser("chat", userEmail)).thenReturn(true);
        when(assistantService.getAssistantReply(anyString()))
                .thenThrow(new RuntimeException("AI failed!"));

        mockMvc.perform(post("/assistant/message")
                        .with(jwt().jwt(j -> j.claim("email", userEmail)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("AI failed!"));
    }

    // ------------------------------------------------------------
    // GET /assistant/enabled (ADMIN/SECURITY required)
    // ------------------------------------------------------------

    @Test
    void shouldReturnChatEnabledStatus_ForAdminUser() throws Exception {
        when(featureFlagService.isFeatureEnabledForUser("chat", userEmail)).thenReturn(true);

        mockMvc.perform(get("/assistant/enabled")
                        .with(jwt().jwt(j -> j.claim("email", userEmail))
                                .authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void shouldRejectUnauthorizedUser_ForEnabledEndpoint() throws Exception {
        mockMvc.perform(get("/assistant/enabled")
                        .with(jwt().jwt(j -> j.claim("email", userEmail))
                                .authorities(() -> "ROLE_USER")))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------
    // GET /assistant/status
    // ------------------------------------------------------------

    @Test
    void shouldReturnChatStatus() throws Exception {
        when(featureFlagService.isFeatureEnabledForUser("chat", userEmail)).thenReturn(true);

        mockMvc.perform(get("/assistant/status")
                        .with(jwt().jwt(j -> j.claim("email", userEmail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));
    }
}
