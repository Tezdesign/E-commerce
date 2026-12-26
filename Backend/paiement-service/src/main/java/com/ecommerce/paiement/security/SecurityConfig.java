package com.ecommerce.paiement.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Paiement = OAuth2 Resource Server : chaque requete doit porter un jeton JWT emis par Keycloak
 * (en-tete Authorization: Bearer ...). Regles :
 * - Swagger, /actuator/health et /actuator/info : libres ; le reste d'Actuator : ADMIN
 * - Webhook de la passerelle : libre (a proteger par une signature en production)
 * - Simulation de panne, remboursement : ADMIN
 * - Tout le reste : CLIENT ou ADMIN (un CLIENT ne voit que ses propres paiements et factures)
 * @EnableMethodSecurity : active aussi @PreAuthorize sur les methodes des controleurs.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        ReponsesSecurite reponses = new ReponsesSecurite();
        http
                // API REST sans session ni cookie : pas de CSRF
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info",
                                "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                        .permitAll()
                        // metrics, loggers (qui permet de CHANGER les logs) : reserves a l'admin
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/paiements/webhook").permitAll()
                        .requestMatchers("/simulation/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/paiements/*/remboursements").hasRole("ADMIN")
                        .anyRequest().hasAnyRole("CLIENT", "ADMIN"))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakRolesConverter()))
                        .authenticationEntryPoint(reponses)
                        .accessDeniedHandler(reponses))
                .exceptionHandling(e -> e.authenticationEntryPoint(reponses).accessDeniedHandler(reponses));
        return http.build();
    }
}
