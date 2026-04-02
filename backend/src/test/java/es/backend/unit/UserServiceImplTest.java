package es.backend.unit;

import es.backend.entity.Subscription;
import es.backend.entity.User;
import es.backend.enums.UserRole;
import es.backend.repositories.UserRepository;
import es.backend.service.impl.UserServiceImpl;
import es.backend.service.SubscriptionService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import org.springframework.security.core.Authentication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private SubscriptionService subscriptionService;

    @Mock
    private Tracer tracer;

    @Mock
    private Span span;

    @InjectMocks
    private UserServiceImpl userService;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        when(tracer.spanBuilder(anyString())).thenReturn(mock(io.opentelemetry.api.trace.SpanBuilder.class));

        io.opentelemetry.api.trace.SpanBuilder spanBuilder = mock(io.opentelemetry.api.trace.SpanBuilder.class);
        when(spanBuilder.startSpan()).thenReturn(span);
        when(tracer.spanBuilder(anyString())).thenReturn(spanBuilder);
    }

    @Test
    void createUser_ShouldAssignDefaultRoleIfNone() {
        User user = new User();
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        User result = userService.createUser(user);

        assertEquals(UserRole.REGISTERED, result.getRole());
        verify(userRepository).save(any(User.class));
    }

    @Test
    void updateUser_ShouldUpdateFieldsIfExists() {
        User existing = new User();
        existing.setId(1L);
        existing.setName("Old");
        existing.setEmail("old@test.com");

        User update = new User();
        update.setName("New");
        update.setEmail("new@test.com");

        when(userRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        User result = userService.updateUser(1L, update);

        assertEquals("New", result.getName());
        assertEquals("new@test.com", result.getEmail());
    }

    @Test
    void assignRole_ShouldChangeUserRole() {
        User user = new User();
        user.setId(1L);
        user.setRole(UserRole.REGISTERED);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        Optional<User> result = userService.assignRole(1L, "admin");

        assertTrue(result.isPresent());
        assertEquals(UserRole.ADMIN, result.get().getRole());
    }

    @Test
    void syncUserFromKeycloak_ShouldCreateUserIfNotExists() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("email", "newuser@test.com");
        claims.put("name", "New User");
        Jwt jwt = Jwt.withTokenValue("token").claims(c -> c.putAll(claims)).header("alg", "none").build();

        when(userRepository.findByEmail("newuser@test.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        User result = userService.syncUserFromKeycloak(jwt);

        assertEquals("newuser@test.com", result.getEmail());
        assertEquals(UserRole.REGISTERED, result.getRole());
    }

    @Test
    void emailExists_ShouldReturnTrueIfEmailFound() {
        when(userRepository.findByEmail("exists@test.com")).thenReturn(Optional.of(new User()));
        assertTrue(userService.emailExists("exists@test.com"));
    }

    @Test
    void emailExists_ShouldReturnFalseIfEmailNotFound() {
        when(userRepository.findByEmail("missing@test.com")).thenReturn(Optional.empty());
        assertFalse(userService.emailExists("missing@test.com"));
    }

    @Test
    void getUserById_ShouldReturnUserIfExists() {
        User user = new User();
        user.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        Optional<User> result = userService.getUserById(1L);

        assertTrue(result.isPresent());
        assertEquals(1L, result.get().getId());
    }

    @Test
    void getAllUsers_ShouldReturnListOfUsers() {
        when(userRepository.findAll()).thenReturn(List.of(new User(), new User()));

        List<User> result = userService.getAllUsers();

        assertEquals(2, result.size());
        verify(userRepository).findAll();
    }

    @Test
    void updateUser_ShouldThrowIfUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () ->
                userService.updateUser(99L, new User())
        );
    }

    @Test
    void deleteUser_ShouldCallRepositoryDelete() {
        doNothing().when(userRepository).deleteById(1L);

        userService.deleteUser(1L);

        verify(userRepository).deleteById(1L);
    }

    @Test
    void getUserByEmail_ShouldReturnIfExists() {
        User user = new User();
        user.setEmail("user@test.com");

        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));

        Optional<User> result = userService.getUserByEmail("user@test.com");

        assertTrue(result.isPresent());
        assertEquals("user@test.com", result.get().getEmail());
    }

    @Test
    void syncUserFromKeycloak_ShouldThrowIfNoEmailInJwt() {
        Jwt jwt = mock(Jwt.class);
        when(jwt.getClaimAsString("email")).thenReturn(null);

        assertThrows(IllegalArgumentException.class, () -> userService.syncUserFromKeycloak(jwt));
    }

    @Test
    void assignRole_ShouldThrowIfInvalidRole() {
        User user = new User();
        user.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThrows(RuntimeException.class, () -> userService.assignRole(1L, "invalidRole"));
    }

    @Test
    void isCurrentUser_ShouldReturnTrueIfAuthenticatedUserMatches() {
        User user = new User();
        user.setId(1L);
        user.setEmail("test@ua.pt");

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        Jwt jwt = Jwt.withTokenValue("token")
                .claim("email", "test@ua.pt")
                .header("alg", "none")
                .build();

        var authentication = mock(org.springframework.security.core.Authentication.class);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(jwt);

        assertTrue(userService.isCurrentUser(1L, authentication));
    }

    @Test
    void isCurrentUser_ShouldReturnFalseIfEmailDoesNotMatch() {
        User user = new User();
        user.setId(1L);
        user.setEmail("different@ua.pt");

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        Jwt jwt = Jwt.withTokenValue("token")
                .claim("email", "test@ua.pt")
                .header("alg", "none")
                .build();

        var authentication = mock(org.springframework.security.core.Authentication.class);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(jwt);

        assertFalse(userService.isCurrentUser(1L, authentication));
    }

    @Test
    void updateUserProfile_ShouldUpdateNameAndEmail() {
        User user = new User();
        user.setId(1L);
        user.setName("Old");
        user.setEmail("old@ua.pt");

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        User result = userService.updateUserProfile(1L, "New", "new@ua.pt");

        assertEquals("New", result.getName());
        assertEquals("new@ua.pt", result.getEmail());
    }

    @Test
    void updateUserProfile_ShouldThrowIfNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () ->
                userService.updateUserProfile(99L, "Name", "Email")
        );
    }

    @Test
    void getUsersByRole_ShouldReturnMatchingUsers() {
        when(userRepository.findByRole(UserRole.ADMIN)).thenReturn(List.of(new User()));

        List<User> result = userService.getUsersByRole(UserRole.ADMIN);

        assertEquals(1, result.size());
        verify(userRepository).findByRole(UserRole.ADMIN);
    }

    @Test
    void getUserByKeycloakUsername_ShouldReturnIfExists() {
        User user = new User();
        user.setEmail("keycloak@test.com");

        when(userRepository.findByEmailContaining("keycloak")).thenReturn(Optional.of(user));

        Optional<User> result = userService.getUserByKeycloakUsername("keycloak");

        assertTrue(result.isPresent());
        assertEquals("keycloak@test.com", result.get().getEmail());
    }

    @Test
    void isCurrentUser_ShouldReturnFalseIfAuthenticationIsNull() {
        assertFalse(userService.isCurrentUser(1L, null));
    }

    @Test
    void isCurrentUser_ShouldReturnFalseIfNotAuthenticated() {
        Authentication auth = mock(Authentication.class);
        when(auth.isAuthenticated()).thenReturn(false);

        assertFalse(userService.isCurrentUser(1L, auth));
    }

    @Test
    void syncUserFromKeycloak_ShouldReturnExistingUserIfPresent() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("email", "existing@test.com");
        Jwt jwt = Jwt.withTokenValue("token")
                .claims(c -> c.putAll(claims))
                .header("alg", "none")
                .build();

        User existing = new User();
        existing.setEmail("existing@test.com");

        when(userRepository.findByEmail("existing@test.com")).thenReturn(Optional.of(existing));

        User result = userService.syncUserFromKeycloak(jwt);

        assertEquals("existing@test.com", result.getEmail());
        verify(userRepository, never()).save(any(User.class)); // não cria novo
    }

    @Test
    void hasActiveSubscription_ShouldDelegateToSubscriptionService() {
        when(subscriptionService.hasActiveSubscription(1L)).thenReturn(true);

        boolean result = userService.hasActiveSubscription(1L);

        assertTrue(result);
        verify(subscriptionService).hasActiveSubscription(1L);
    }

    @Test
    void getUserSubscription_ShouldDelegateToSubscriptionService() {
        Subscription sub = new Subscription();
        sub.setId(100L);

        when(subscriptionService.getUserSubscription(1L)).thenReturn(Optional.of(sub));

        Optional<Subscription> result = userService.getUserSubscription(1L);

        assertTrue(result.isPresent());
        assertEquals(100L, result.get().getId());
        verify(subscriptionService).getUserSubscription(1L);
    }
}
