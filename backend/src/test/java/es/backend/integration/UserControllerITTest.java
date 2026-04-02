package es.backend.integration;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import es.backend.service.SubscriptionService;
import es.backend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;

import es.backend.configs.TestSecurityConfig;
import es.backend.controller.UserController;
import es.backend.entity.Subscription;
import es.backend.entity.User;
import es.backend.enums.SubscriptionPlan;
import es.backend.enums.UserRole;

@WebMvcTest(UserController.class)
@Import(TestSecurityConfig.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserControllerITTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService userService;

    @MockBean
    private SubscriptionService subscriptionService;

    @Autowired
    private ObjectMapper objectMapper;

    private User user;
    private Subscription subscription;
    private Jwt jwt;

    @BeforeEach
    void setup() {

        user = User.builder()
                .id(1L)
                .name("John Doe")
                .email("john@example.com")
                .keycloakId("keycloak-123")
                .role(UserRole.REGISTERED)
                .balance(BigDecimal.ZERO)
                .build();

        subscription = Subscription.builder()
                .id(1L)
                .user(user)
                .plan(SubscriptionPlan.PREMIUM)
                .isActive(true)
                .startDate(LocalDateTime.now())
                .endDate(LocalDateTime.now().plusDays(30))
                .build();

        jwt = Jwt.withTokenValue("fake-jwt")
                .header("alg", "none")
                .claim("sub", "keycloak-123")
                .claim("email", "john@example.com")
                .claim("name", "John Doe")
                .claim("preferred_username", "johndoe")
                .claim("realm_access", Map.of("roles", List.of("ADMIN")))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        when(userService.syncUserFromKeycloak(Mockito.any())).thenReturn(user);

        // DEFAULT MOCKS
        Mockito.when(userService.getAuthUserOrNull()).thenReturn(user);
        Mockito.lenient().when(userService.getAuthUserOrNull()).thenReturn(user);
        when(userService.getUserByEmail("john@example.com")).thenReturn(Optional.of(user));
        when(userService.getUserById(1L)).thenReturn(Optional.of(user));
    }

    // ==================== GET /users/me ====================

    @Test
    void shouldReturnCurrentUser() throws Exception {
        when(subscriptionService.getUserSubscription(1L)).thenReturn(Optional.of(subscription));

        mockMvc.perform(get("/users/me").with(jwt().jwt(jwt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("john@example.com"))
                .andExpect(jsonPath("$.name").value("John Doe"))
                .andExpect(jsonPath("$.role").value("REGISTERED"));
    }

    // ==================== PUT /users/me ====================

    @Test
    void shouldUpdateCurrentUserSuccessfully() throws Exception {
        UserController.UserProfileUpdateRequest update = new UserController.UserProfileUpdateRequest();
        update.setName("Jane Doe");
        update.setEmail("jane@example.com");

        User updated = user.toBuilder()
                .name("Jane Doe")
                .email("jane@example.com")
                .build();

        when(userService.updateUserProfile(1L, "Jane Doe", "jane@example.com"))
                .thenReturn(updated);

        mockMvc.perform(put("/users/me")
                        .with(jwt().jwt(jwt))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Jane Doe"))
                .andExpect(jsonPath("$.email").value("jane@example.com"));
    }

    // ==================== GET /users ====================

    @Test
    void shouldReturnAllUsers() throws Exception {

        User user2 = User.builder()
                .id(2L)
                .name("Bob")
                .email("bob@example.com")
                .role(UserRole.REGISTERED)
                .build();

        when(userService.getAllUsers()).thenReturn(List.of(user, user2));

        mockMvc.perform(get("/users").with(jwt().jwt(jwt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    // ==================== GET /users/{id} ====================

    @Test
    void shouldReturnUserById() throws Exception {
        when(userService.getUserById(1L)).thenReturn(Optional.of(user));

        mockMvc.perform(get("/users/{id}", 1L).with(jwt().jwt(jwt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("john@example.com"));
    }

    @Test
    void shouldReturn404WhenUserNotFound() throws Exception {
        when(userService.getUserById(99999L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/users/{id}", 99999L).with(jwt().jwt(jwt)))
                .andExpect(status().isNotFound());
    }

    // ==================== POST /users ====================

    @Test
    void shouldCreateUserSuccessfully() throws Exception {
        User newUser = User.builder()
                .name("Alice Smith")
                .email("alice@example.com")
                .role(UserRole.REGISTERED)
                .build();

        User saved = newUser.toBuilder().id(10L).build();

        when(userService.createUser(newUser)).thenReturn(saved);

        mockMvc.perform(post("/users")
                        .with(jwt().jwt(jwt))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"));
    }

    // ==================== DELETE /users/{id} ====================

    @Test
    void shouldDeleteUserSuccessfully() throws Exception {

        when(userService.getUserById(1L)).thenReturn(Optional.of(user));

        mockMvc.perform(delete("/users/{id}", 1L)
                        .with(jwt().jwt(jwt))
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    // ==================== POST /users/{id}/assign-role ====================

    @Test
    void shouldAssignRoleSuccessfully() throws Exception {

        User updated = user.toBuilder().role(UserRole.ADMIN).build();

        when(userService.assignRole(1L, "ADMIN")).thenReturn(Optional.of(updated));

        UserController.AssignRoleRequest req = new UserController.AssignRoleRequest();
        req.setRole("ADMIN");

        mockMvc.perform(post("/users/{id}/assign-role", 1L)
                        .with(jwt().jwt(jwt))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void shouldReturn404WhenAssignRoleUserNotFound() throws Exception {

        when(userService.assignRole(999L, "ADMIN")).thenReturn(Optional.empty());

        UserController.AssignRoleRequest req = new UserController.AssignRoleRequest();
        req.setRole("ADMIN");

        mockMvc.perform(post("/users/{id}/assign-role", 999L)
                        .with(jwt().jwt(jwt))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());
    }

    // ==================== GET /users/check-email ====================

    @Test
    void shouldReturnTrueWhenEmailExists() throws Exception {

        when(userService.emailExists("john@example.com")).thenReturn(true);

        mockMvc.perform(get("/users/check-email")
                        .with(jwt().jwt(jwt))
                        .param("email", "john@example.com"))
                .andExpect(status().isOk())
                .andExpect(content().string("true"));
    }

    @Test
    void shouldReturnFalseWhenEmailDoesNotExist() throws Exception {

        when(userService.emailExists("notfound@mail.com")).thenReturn(false);

        mockMvc.perform(get("/users/check-email")
                        .with(jwt().jwt(jwt))
                        .param("email", "notfound@mail.com"))
                .andExpect(status().isOk())
                .andExpect(content().string("false"));
    }
}
