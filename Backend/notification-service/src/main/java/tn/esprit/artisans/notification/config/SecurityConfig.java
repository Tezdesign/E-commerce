package tn.esprit.artisans.notification.config;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.security.config.Customizer;

/**
 * Chapitre 8 : Notifications est un OAuth2 Resource Server.
 * Il vérifie les jetons JWT émis par Keycloak (même realm que la Gateway)
 * et autorise chaque requête selon les rôles "user" et "admin".
 */
@Configuration
public class SecurityConfig {

    /** Rôles du realm de l'équipe (tunicraft) -> rôles utilisés par ce service. */
    private static final Map<String, String> ROLES_GROUPE = Map.of(
            "CLIENT", "user", "ARTISAN", "user", "LIVREUR", "user", "FOURNISSEUR", "user", "ADMIN", "admin");

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable()) // API sans état, authentifiée par jeton
            .cors(Customizer.withDefaults()) // front Angular (localhost:4200)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/error").permitAll()
                // Observabilité : Eureka a besoin de health/info
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                .requestMatchers("/actuator/**").hasRole("admin")
                // Documentation Swagger
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                // Administration
                .requestMatchers("/api/modeles/**", "/api/simulation/**").hasRole("admin")
                .requestMatchers(HttpMethod.GET, "/api/notifications").hasRole("admin")
                .requestMatchers(HttpMethod.POST, "/api/notifications/*/relancer").hasRole("admin")
                // Utilisateur connecté : ses propres notifications
                .requestMatchers("/api/notifications/**").hasAnyRole("user", "admin")
                .anyRequest().denyAll())
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtConverter())));
        return http.build();
    }

    /**
     * CORS : autorise le front Angular (autre origine) à appeler l'API avec son jeton.
     * Derrière la Gateway, c'est elle qui portera cette configuration.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:4200}") List<String> origines) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origines);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setExposedHeaders(List.of("Location"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    /**
     * Keycloak place les rôles dans realm_access.roles et resource_access.<client>.roles,
     * pas dans "scope" : ce convertisseur les transforme en ROLE_user / ROLE_admin.
     */
    @Bean
    public JwtAuthenticationConverter keycloakJwtConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(extraireRoles());
        return converter;
    }

    private Converter<Jwt, Collection<GrantedAuthority>> extraireRoles() {
        return jwt -> {
            Set<String> roles = new LinkedHashSet<>();

            Map<String, Object> realmAccess = jwt.getClaim("realm_access");
            if (realmAccess != null && realmAccess.get("roles") instanceof Collection<?> r) {
                r.forEach(role -> roles.add(role.toString()));
            }
            Map<String, Object> resourceAccess = jwt.getClaim("resource_access");
            if (resourceAccess != null) {
                for (Object client : resourceAccess.values()) {
                    if (client instanceof Map<?, ?> m && m.get("roles") instanceof Collection<?> r) {
                        r.forEach(role -> roles.add(role.toString()));
                    }
                }
            }
            return roles.stream()
                    .map(role -> ROLES_GROUPE.getOrDefault(role, role))
                    .distinct()
                    .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
        };
    }
}
