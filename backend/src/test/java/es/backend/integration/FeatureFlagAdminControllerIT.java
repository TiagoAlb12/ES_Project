package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.FeatureFlagAdminController;
import es.backend.dto.SetTraitRequest;
import es.backend.service.FeatureFlagService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FeatureFlagAdminController.class)
@AutoConfigureMockMvc
class FeatureFlagAdminControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FeatureFlagService featureFlagService;

    @Autowired
    private ObjectMapper objectMapper;

    private String userEmail;

    @BeforeEach
    void setup() {
        userEmail = "admin@gmail.com";
    }

    @Test
    void shouldReturnTestFlagsmithResultsSuccessfully() throws Exception {
        when(featureFlagService.isFeatureEnabledForUser(anyString(), anyString())).thenReturn(true);
        when(featureFlagService.getAllUserFeatures(anyString())).thenReturn(Map.of("featureX", true));

        mockMvc.perform(get("/admin/feature-flags/test")
                        .with(jwt().jwt(j -> j.claim("email", userEmail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscription_enabled").value(true))
                .andExpect(jsonPath("$.is_admin_segment_user").value(true))
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.current_user").value(userEmail));
    }

    @Test
    void shouldHandleExceptionGracefullyInTestEndpoint() throws Exception {
        when(featureFlagService.isFeatureEnabledForUser(anyString(), anyString()))
                .thenThrow(new RuntimeException("Flagsmith unavailable"));

        mockMvc.perform(get("/admin/feature-flags/test")
                        .with(jwt().jwt(j -> j.claim("email", userEmail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("error"))
                .andExpect(jsonPath("$.error").value("Flagsmith unavailable"));
    }

    @Test
    void shouldReturnUserFlagsSuccessfully() throws Exception {
        Map<String, Object> fakeFlags = Map.of("premium_features", true);
        when(featureFlagService.getAllUserFeatures("user123")).thenReturn(fakeFlags);

        mockMvc.perform(get("/admin/feature-flags/user/{userId}", "user123")
                        .with(jwt().authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.features.premium_features").value(true))
                .andExpect(jsonPath("$.user_id").value("user123"));
    }

    @Test
    void shouldSetUserTraitSuccessfully() throws Exception {
        SetTraitRequest request = new SetTraitRequest();
        request.setTraitKey("tier");
        request.setTraitValue("premium");

        mockMvc.perform(post("/admin/feature-flags/user/{userId}/trait", "user123")
                        .with(jwt().authorities(() -> "ROLE_ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("trait_set"))
                .andExpect(jsonPath("$.trait_key").value("tier"))
                .andExpect(jsonPath("$.trait_value").value("premium"))
                .andExpect(jsonPath("$.user_id").value("user123"));
    }

    @Test
    void shouldReturnPermanentSpaceStatusSuccessfully() throws Exception {
        when(featureFlagService.isFeatureEnabledForUser("subscription_enabled", userEmail)).thenReturn(true);
        when(featureFlagService.getFeatureValueForUser("permanant_space", userEmail)).thenReturn("ENABLED");

        mockMvc.perform(get("/admin/feature-flags/permanent-space/status")
                        .with(jwt().jwt(j -> j.claim("email", userEmail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feature_enabled").value(true))
                .andExpect(jsonPath("$.feature_value").value("ENABLED"))
                .andExpect(jsonPath("$.feature_name").value("permanant_space"))
                .andExpect(jsonPath("$.is_admin_segment_user").value(true));
    }

    @Test
    void shouldReturnPermanentSpaceForUserSuccessfully() throws Exception {
        when(featureFlagService.isFeatureEnabledForUser("permanant_space", "user123")).thenReturn(true);
        when(featureFlagService.getFeatureValueForUser("permanant_space", "user123")).thenReturn("ENABLED");
        when(featureFlagService.getAllUserFeatures("user123")).thenReturn(Map.of("featureA", true));

        mockMvc.perform(get("/admin/feature-flags/permanent-space/user/{userId}", "user123")
                        .with(jwt().authorities(() -> "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user_id").value("user123"))
                .andExpect(jsonPath("$.permanant_space_enabled").value(true))
                .andExpect(jsonPath("$.permanant_space_value").value("ENABLED"))
                .andExpect(jsonPath("$.all_user_features.featureA").value(true));
    }

    @Test
    void shouldReturnAdminAccessDebugInfoSuccessfully() throws Exception {
        when(featureFlagService.isFeatureEnabledForUser("subscription_enabled", userEmail)).thenReturn(true);
        when(featureFlagService.isFeatureEnabledForUser("permanant_space", userEmail)).thenReturn(true);
        when(featureFlagService.getAllUserFeatures(userEmail)).thenReturn(Map.of("featureZ", true));

        mockMvc.perform(get("/admin/feature-flags/debug/admin-access")
                        .with(jwt().jwt(j -> j.claim("email", userEmail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user_email").value(userEmail))
                .andExpect(jsonPath("$.subscription_enabled").value(true))
                .andExpect(jsonPath("$.permanant_space").value(true))
                .andExpect(jsonPath("$.has_full_admin_access").value(true))
                .andExpect(jsonPath("$.isAdminSegmentUser").value(true))
                .andExpect(jsonPath("$.all_features.featureZ").value(true));
    }

    @Test
    void shouldHandleFalseAdminAccessGracefully() throws Exception {
        when(featureFlagService.isFeatureEnabledForUser(anyString(), anyString())).thenReturn(false);
        when(featureFlagService.getAllUserFeatures(anyString())).thenReturn(new HashMap<>());

        mockMvc.perform(get("/admin/feature-flags/debug/admin-access")
                        .with(jwt().jwt(j -> j.claim("email", userEmail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscription_enabled").value(false))
                .andExpect(jsonPath("$.permanant_space").value(false))
                .andExpect(jsonPath("$.has_full_admin_access").value(false))
                .andExpect(jsonPath("$.isAdminSegmentUser").value(false));
    }

    @Test
    void shouldHandleExceptionInPermanentSpaceStatusGracefully() throws Exception {
        when(featureFlagService.isFeatureEnabledForUser(anyString(), anyString()))
                .thenThrow(new RuntimeException("Feature unavailable"));

        mockMvc.perform(get("/admin/feature-flags/permanent-space/status")
                        .with(jwt().jwt(j -> j.claim("email", userEmail))))
                .andExpect(status().isOk());
    }
}
