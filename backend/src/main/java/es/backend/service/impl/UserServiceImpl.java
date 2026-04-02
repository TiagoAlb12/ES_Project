package es.backend.service.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import es.backend.entity.Subscription;
import es.backend.entity.User;
import es.backend.enums.UserRole;
import es.backend.repositories.UserRepository;
import es.backend.service.SubscriptionService;
import es.backend.service.UserService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import jakarta.persistence.EntityNotFoundException;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final SubscriptionService subscriptionService;
    private final Tracer tracer;

    public UserServiceImpl(UserRepository userRepository, SubscriptionService subscriptionService, Tracer tracer) {
        this.userRepository = userRepository;
        this.subscriptionService = subscriptionService;
        this.tracer = tracer;
    }

    @Override
    public User createUser(User user) {
        Span span = tracer.spanBuilder("UserService.createUser").startSpan();
        try {
            span.setAttribute("user.email", user.getEmail());
            span.setAttribute("user.role", String.valueOf(user.getRole()));
            if (user.getRole() == null) {
                user.setRole(UserRole.REGISTERED);
            }
            return userRepository.save(user);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error creating user");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<User> getUserById(Long id) {
        Span span = tracer.spanBuilder("UserService.getUserById").startSpan();
        try {
            span.setAttribute("user.id", id);
            return userRepository.findById(id);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error getting user by ID");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public List<User> getAllUsers() {
        Span span = tracer.spanBuilder("UserService.getAllUsers").startSpan();
        try {
            List<User> users = userRepository.findAll();
            span.setAttribute("users.count", users.size());
            return users;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error listing users");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public User updateUser(Long id, User userDetails) {
        Span span = tracer.spanBuilder("UserService.updateUser").startSpan();
        try {
            span.setAttribute("user.id", id);
            return userRepository.findById(id)
                    .map(user -> {
                        user.setName(userDetails.getName());
                        user.setEmail(userDetails.getEmail());
                        return userRepository.save(user);
                    })
                    .orElseThrow(() -> new EntityNotFoundException("User not found"));
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error updating user");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public void deleteUser(Long id) {
        Span span = tracer.spanBuilder("UserService.deleteUser").startSpan();
        try {
            span.setAttribute("user.id", id);
            userRepository.deleteById(id);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error deleting user");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<User> getUserByEmail(String email) {
        Span span = tracer.spanBuilder("UserService.getUserByEmail").startSpan();
        try {
            span.setAttribute("user.email", email);
            return userRepository.findByEmail(email);
        } finally {
            span.end();
        }
    }

    @Override
    public User syncUserFromKeycloak(Jwt jwt) {
        Span span = tracer.spanBuilder("UserService.syncUserFromKeycloak").startSpan();
        try {
            String email = jwt.getClaimAsString("email");
            String name = jwt.getClaimAsString("name");
            String username = jwt.getClaimAsString("preferred_username");

            span.setAttribute("jwt.email", email);
            span.setAttribute("jwt.username", username);

            if (email == null || email.isEmpty()) {
                throw new IllegalArgumentException("JWT does not contain an email claim");
            }

            return getUserByEmail(email)
                    .orElseGet(() -> {
                        User newUser = new User();
                        newUser.setEmail(email);
                        newUser.setName(name != null ? name : (username != null ? username : email.split("@")[0]));
                        newUser.setRole(UserRole.REGISTERED);
                        return createUser(newUser);
                    });
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error syncing user from Keycloak");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<User> assignRole(Long id, String role) {
        Span span = tracer.spanBuilder("UserService.assignRole").startSpan();
        try {
            span.setAttribute("user.id", id);
            span.setAttribute("new.role", role);
            return userRepository.findById(id)
                    .map(user -> {
                        try {
                            UserRole userRole = UserRole.valueOf(role.toUpperCase());
                            user.setRole(userRole);
                            return userRepository.save(user);
                        } catch (IllegalArgumentException e) {
                            throw new RuntimeException("Invalid role: " + role);
                        }
                    });
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error assigning role");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public boolean isCurrentUser(Long userId, Authentication authentication) {
        Span span = tracer.spanBuilder("UserService.isCurrentUser").startSpan();
        try {
            if (authentication == null || !authentication.isAuthenticated()) {
                span.setAttribute("auth.valid", false);
                return false;
            }

            Jwt jwt = (Jwt) authentication.getPrincipal();
            String email = jwt.getClaimAsString("email");
            span.setAttribute("auth.email", email);

            Optional<User> user = getUserById(userId);
            return user.map(u -> u.getEmail().equals(email)).orElse(false);
        } finally {
            span.end();
        }
    }

    public User updateUserProfile(Long id, String name, String email) {
        Span span = tracer.spanBuilder("UserService.updateUserProfile").startSpan();
        try {
            span.setAttribute("user.id", id);
            return userRepository.findById(id)
                    .map(user -> {
                        if (name != null) user.setName(name);
                        if (email != null) user.setEmail(email);
                        return userRepository.save(user);
                    })
                    .orElseThrow(() -> new EntityNotFoundException("User not found"));
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error updating user profile");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public List<User> getUsersByRole(UserRole role) {
        Span span = tracer.spanBuilder("UserService.getUsersByRole").startSpan();
        try {
            span.setAttribute("user.role", role.name());
            List<User> users = userRepository.findByRole(role);
            span.setAttribute("users.count", users.size());
            return users;
        } finally {
            span.end();
        }
    }

    public boolean emailExists(String email) {
        Span span = tracer.spanBuilder("UserService.emailExists").startSpan();
        try {
            span.setAttribute("user.email", email);
            return userRepository.findByEmail(email).isPresent();
        } finally {
            span.end();
        }
    }

    public Optional<User> getUserByKeycloakUsername(String username) {
        Span span = tracer.spanBuilder("UserService.getUserByKeycloakUsername").startSpan();
        try {
            span.setAttribute("username", username);
            return userRepository.findByEmailContaining(username);
        } finally {
            span.end();
        }
    }

    @Override
    public boolean hasActiveSubscription(Long userId) {
        Span span = tracer.spanBuilder("UserService.hasActiveSubscription").startSpan();
        try {
            span.setAttribute("user.id", userId);
            return subscriptionService.hasActiveSubscription(userId);
        } finally {
            span.end();
        }
    }

    @Override
    public Optional<Subscription> getUserSubscription(Long userId) {
        Span span = tracer.spanBuilder("UserService.getUserSubscription").startSpan();
        try {
            span.setAttribute("user.id", userId);
            return subscriptionService.getUserSubscription(userId);
        } finally {
            span.end();
        }
    }

    @Override
    public User getAuthUserOrNull() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();

            if (auth == null || !auth.isAuthenticated()) {
                return null;
            }

            if (!(auth.getPrincipal() instanceof Jwt jwt)) {
                return null;
            }

            String email = jwt.getClaimAsString("email");

            return userRepository.findByEmail(email).orElse(null);

        } catch (Exception e) {
            return null;
        }
    }
}
