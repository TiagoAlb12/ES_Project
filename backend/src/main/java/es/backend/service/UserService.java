package es.backend.service;

import es.backend.entity.User;
import es.backend.entity.Subscription;
import es.backend.enums.UserRole;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Optional;

public interface UserService {
    User createUser(User user);
    Optional<User> getUserById(Long id);
    List<User> getAllUsers();
    User updateUser(Long id, User userDetails);
    void deleteUser(Long id);
    Optional<User> getUserByEmail(String email);
    User syncUserFromKeycloak(Jwt jwt);
    Optional<User> assignRole(Long id, String role);
    boolean isCurrentUser(Long userId, Authentication authentication);
    User updateUserProfile(Long id, String name, String email);
    List<User> getUsersByRole(UserRole role);
    boolean emailExists(String email);
    Optional<User> getUserByKeycloakUsername(String username);
    boolean hasActiveSubscription(Long userId);
    Optional<Subscription> getUserSubscription(Long userId);
    User getAuthUserOrNull();
}