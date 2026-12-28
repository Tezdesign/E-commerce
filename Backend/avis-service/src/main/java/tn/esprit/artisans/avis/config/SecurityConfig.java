package tn.esprit.artisans.avis.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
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

/**
 * Chapitre 8 : Avis est un OAuth2 Resource Server.
 * Il vérifie les jetons JWT de Keycloak (realm "tunicraft") et les rôles CLIENT, ARTISAN, ADMIN.
 * La lecture des avis et des notes est publique ; "qui est l'auteur" est vérifié dans AvisServiceImpl.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable()) // API sans état, authentifiée par jeton
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/error").permitAll()
                // Observabilité : Eureka a besoin de health/info
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                .requestMatchers("/actuator/**").hasRole("ADMIN")
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                // Modération et simulation
                .requestMatchers("/api/simulation/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/avis/moderation", "/api/avis/*/signalements").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/avis/*/statut").hasRole("ADMIN")
                // Client
                .requestMatchers(HttpMethod.GET, "/api/avis/me").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/avis/*/signalements").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/avis").hasRole("CLIENT")
                .requestMatchers(HttpMethod.PUT, "/api/avis/*").hasRole("CLIENT")
                .requestMatchers(HttpMethod.DELETE, "/api/avis/*").hasAnyRole("CLIENT", "ADMIN")
                // Lecture publique
                .requestMatchers(HttpMethod.GET, "/api/avis", "/api/avis/*", "/api/produits/**", "/api/artisans/**")
                    .permitAll()
                .anyRequest().denyAll())
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtConverter())));
        return http.build();
    }

    /** CORS pour le front Angular en mode démo. Derrière la Gateway, c'est elle qui s'en charge. */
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

    /** Keycloak place les rôles du realm dans realm_access.roles, pas dans "scope". */
    @Bean
    public JwtAuthenticationConverter keycloakJwtConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::rolesDuRealm);
        return converter;
    }

    private static Collection<GrantedAuthority> rolesDuRealm(Jwt jwt) {
        Map<String, Object> acces = jwt.getClaim("realm_access");
        if (acces == null || !(acces.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream().<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
    }
}
