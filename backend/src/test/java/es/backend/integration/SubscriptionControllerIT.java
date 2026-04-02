package es.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.backend.controller.SubscriptionController;
import es.backend.entity.Subscription;
import es.backend.entity.User;
import es.backend.enums.SubscriptionPlan;
import es.backend.service.SubscriptionService;
import es.backend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import es.backend.service.FeatureFlagService;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SubscriptionController.class)
@AutoConfigureMockMvc
class SubscriptionControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SubscriptionService subscriptionService;

    @MockBean
    private UserService userService;

    @Autowired
    private ObjectMapper objectMapper;

    private Jwt jwt;
    private String userEmail;
    private User mockUser;
    private Subscription mockSubscription;

    private SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor adminJwt() {
        return jwt().jwt(j -> j.claim("email", userEmail));
    }

    @BeforeEach
    void setup() {
        userEmail = "admin@gmail.com";
        jwt = Jwt.withTokenValue("fake-jwt")
                .header("alg", "none")
                .claim("email", userEmail)
                .build();

        mockUser = new User();
        mockUser.setId(1L);
        mockUser.setEmail(userEmail);

        mockSubscription = new Subscription();
        mockSubscription.setId(10L);
        mockSubscription.setPlan(SubscriptionPlan.PREMIUM);
        mockSubscription.setStartDate(LocalDateTime.now());
        mockSubscription.setEndDate(LocalDateTime.now().plusDays(30));
        mockSubscription.setIsActive(true);
    }

    // /plans

    @Test
    void shouldReturnPlansForUser() throws Exception {
        mockMvc.perform(get("/subscriptions/plans").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plans.PREMIUM.name").value("Premium Plan"))
                .andExpect(jsonPath("$.user_email").value(userEmail));
    }

    // /my-subscription

    @Test
    void shouldReturnMySubscriptionSuccessfully() throws Exception {
        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(mockUser);
        when(subscriptionService.getUserSubscription(1L)).thenReturn(Optional.of(mockSubscription));

        mockMvc.perform(get("/subscriptions/my-subscription").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("PREMIUM"));
    }

    @Test
    void shouldReturnNoActiveSubscriptionMessage() throws Exception {
        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(mockUser);
        when(subscriptionService.getUserSubscription(1L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/subscriptions/my-subscription").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("No active subscription"));
    }

    // /purchase

    @Test
    void shouldPurchaseSubscriptionSuccessfully() throws Exception {
        SubscriptionController.SubscriptionPurchaseRequest request = new SubscriptionController.SubscriptionPurchaseRequest();
        request.setPlan(SubscriptionPlan.PREMIUM);
        request.setDurationDays(30);
        request.setPrice(49.99);

        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(mockUser);
        when(subscriptionService.createSubscription(any(), any(), anyInt(), anyDouble())).thenReturn(mockSubscription);

        mockMvc.perform(post("/subscriptions/purchase")
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.subscription.plan").value("PREMIUM"));
    }

    @Test
    void shouldHandleErrorDuringPurchaseSubscription() throws Exception {
        SubscriptionController.SubscriptionPurchaseRequest request = new SubscriptionController.SubscriptionPurchaseRequest();
        request.setPlan(SubscriptionPlan.PREMIUM);
        request.setDurationDays(30);
        request.setPrice(49.99);

        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(mockUser);
        when(subscriptionService.createSubscription(any(), any(), anyInt(), anyDouble()))
                .thenThrow(new RuntimeException("Payment error"));

        mockMvc.perform(post("/subscriptions/purchase")
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("ERROR"));
    }

    // /check-active

    @Test
    void shouldReturnActiveSubscriptionStatus() throws Exception {
        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(mockUser);
        when(subscriptionService.hasActiveSubscription(1L)).thenReturn(true);
        when(subscriptionService.hasPremiumSubscription(1L)).thenReturn(true);
        when(subscriptionService.getUserSubscription(1L)).thenReturn(Optional.of(mockSubscription));

        mockMvc.perform(get("/subscriptions/check-active").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasActiveSubscription").value(true))
                .andExpect(jsonPath("$.hasPremiumSubscription").value(true))
                .andExpect(jsonPath("$.subscription.plan").value("PREMIUM"));
    }

    // /cancel

    @Test
    void shouldCancelSubscriptionSuccessfully() throws Exception {
        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(mockUser);
        when(subscriptionService.getUserSubscription(1L)).thenReturn(Optional.of(mockSubscription));

        mockMvc.perform(post("/subscriptions/cancel").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Subscription cancelled successfully"));
    }

    @Test
    void shouldReturnErrorWhenCancelWithoutActiveSubscription() throws Exception {
        when(userService.syncUserFromKeycloak(any(Jwt.class))).thenReturn(mockUser);
        when(subscriptionService.getUserSubscription(1L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/subscriptions/cancel").with(adminJwt()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("No active subscription found"));
    }

    // /status

    @Test
    void shouldReturnSubscriptionStatus() throws Exception {
        mockMvc.perform(get("/subscriptions/status").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceEnabled").value(true))
                .andExpect(jsonPath("$.user_email").value(userEmail));
    }

    // /info

    @Test
    void shouldReturnServiceInfo() throws Exception {
        mockMvc.perform(get("/subscriptions/info").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("Premium Parking Subscription"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.user_email").value(userEmail));
    }
}