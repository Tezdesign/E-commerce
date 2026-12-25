package tn.esprit.gateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

// La Gateway verifie le jeton ; les roles (ADMIN, ARTISAN...) sont verifies par chaque microservice.
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

	@Bean
	public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
		return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
				.authorizeExchange(exchange -> exchange
						.pathMatchers("/actuator/health", "/swagger-ui.html", "/swagger-ui/**", "/webjars/**",
								"/v3/api-docs/**", "/catalogue/v3/api-docs/**", "/catalogue/actuator/health",
								"/commun/v3/api-docs/**", "/commun/actuator/health").permitAll()
						// lecture publique du catalogue (fiche Catalogue)
						.pathMatchers(HttpMethod.GET, "/catalogue/categories/**", "/catalogue/produits/**").permitAll()
						.pathMatchers(HttpMethod.GET, "/commun/recherche/**", "/commun/recommandations/produits/**").permitAll()
						.anyExchange().authenticated())
				.oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
				.build();
	}
}
