package es.backend.repositories;

import es.backend.entity.User;
import es.backend.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    
    Optional<User> findByEmail(String email);
    
    List<User> findByRole(UserRole role);
    
    Optional<User> findByEmailContaining(String username);
    
    boolean existsByEmail(String email);
}