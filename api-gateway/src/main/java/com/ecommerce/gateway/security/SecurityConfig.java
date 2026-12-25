package com.ecommerce.gateway.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * La Gateway est un OAuth2 Resource Server : elle verifie le jeton JWT de Keycloak
 * (signature, emetteur, expiration) AVANT de router la requete vers un microservice.
 * Sans jeton valide : 401, la requete n'atteint jamais Paiement.
 * Le jeton est transmis tel quel au microservice (en-tete Authorization), qui verifie ensuite les roles.
 *
 * La Gateway tourne sur WebFlux : on utilise SecurityWebFilterChain / ServerHttpSecurity
 * (et non SecurityFilterChain / HttpSecurity comme dans un microservice Spring MVC).
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchange -> exchange
                        // Portail Swagger unifie et contrats OpenAPI : consultables sans jeton
                        .pathMatchers("/swagger-ui.html", "/swagger-ui/**", "/webjars/**",
                                "/v3/api-docs/**", "/paiement/v3/api-docs").permitAll()
                        .pathMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        // Repli du Circuit Breaker (appel interne forward:)
                        .pathMatchers("/fallback/**").permitAll()
                        // Tout le reste (dont /paiements/**, /factures/**, /actuator/gateway/**) : jeton obligatoire
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }
}
