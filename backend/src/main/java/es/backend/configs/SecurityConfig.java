package es.backend.configs;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.http.HttpMethod;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@Profile("!test") 
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors().and()
            .csrf().disable()
            .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            .and()
            .authorizeHttpRequests(authz -> authz
                // Public endpoints
                .requestMatchers("/api/public/**").permitAll()
                .requestMatchers("/api/assistant/**").permitAll()
                .requestMatchers("/assistant/**").permitAll()
                .requestMatchers("/swagger-ui/**", "/api-docs/**").permitAll()
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers("/actuator/prometheus", "/actuator/prometheus/**").permitAll()
                .requestMatchers("/actuator/info", "/actuator/info/**").permitAll()
                .requestMatchers("/actuator/**").permitAll()
                
                // Parking endpoints
                .requestMatchers("/parkingzone/**").permitAll()
                .requestMatchers("/parkingspace/**").permitAll()
                .requestMatchers("/parking/**").permitAll()
                
                // Payment endpoints
                .requestMatchers("/payments/**").permitAll()
                .requestMatchers("/payment/**").permitAll()
                
                // Parking pass endpoints
                .requestMatchers(HttpMethod.POST, "/parkingpass/unregistered/**").permitAll()
                .requestMatchers(HttpMethod.DELETE, "/parkingpass/unregistered/**").permitAll()
                .requestMatchers("/parkingpass/**").permitAll()
                
                // Subscription endpoints
                .requestMatchers("/subscriptions/**").permitAll()
                
                // Admin endpoints
                .requestMatchers("/admin/feature-toggles/**").permitAll()
                .requestMatchers("/admin/feature-flags/**").permitAll()
                
                // Endpoints com roles específicos
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/security/**").hasAnyRole("SECURITY", "ADMIN")
                .requestMatchers("/api/user/**").hasAnyRole("REGISTERED", "SECURITY", "ADMIN")
                .requestMatchers("/gate/**").hasAnyRole("ADMIN", "SECURITY")
                .requestMatchers("/balance/**").hasAnyRole("REGISTERED", "SECURITY", "ADMIN")
                
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakJwtAuthenticationConverter()))
            );
        return http.build();
    }
}