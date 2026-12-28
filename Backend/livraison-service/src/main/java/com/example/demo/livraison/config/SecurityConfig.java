package com.example.demo.livraison.config;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Atelier "Sécurisation d'un microservice avec Keycloak".
 * Livraison valide les jetons JWT émis par Keycloak (OAuth 2.0) et autorise
 * chaque requête selon les rôles LIVREUR et ADMIN du realm tunicraft.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable()) // API sans état, authentifiée par jeton
            .authorizeHttpRequests(auth -> auth
                // Observabilité (Eureka et le dashboard ont besoin de health/info)
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                .requestMatchers("/actuator/**").hasRole("ADMIN")
                // Documentation Swagger
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()

                // Le client ne lit que le code de sa propre commande (vérifié dans le service)
                .requestMatchers(HttpMethod.GET, "/api/livraisons/commande/*/code").hasRole("CLIENT")
                // Lecture : noms et téléphones des clients, réservés au livreur et à l'admin
                .requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole("LIVREUR", "ADMIN")

                // Actions terrain du livreur
                .requestMatchers(HttpMethod.POST,
                        "/api/livraisons/*/collecter",
                        "/api/livraisons/*/demarrer",
                        "/api/livraisons/*/confirmer",
                        "/api/livraisons/*/echec",
                        "/api/tournees/*/demarrer",
                        "/api/tournees/*/terminer").hasAnyRole("LIVREUR", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/livreurs/*/disponibilite").hasAnyRole("LIVREUR", "ADMIN")

                // Tout le reste (création, affectation, annulation, modification, suppression) : admin
                .requestMatchers("/api/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtConverter())));
        return http.build();
    }

    /**
     * Keycloak place les rôles dans le jeton (realm_access.roles et
     * resource_access.<client>.roles) et non dans "scope" : sans ce
     * convertisseur, hasRole("admin") ne fonctionnerait jamais.
     */
    @Bean
    public JwtAuthenticationConverter keycloakJwtConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(extractRoles());
        return converter;
    }

    @SuppressWarnings("unchecked")
    private Converter<Jwt, Collection<GrantedAuthority>> extractRoles() {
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
                    .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
        };
    }
}
