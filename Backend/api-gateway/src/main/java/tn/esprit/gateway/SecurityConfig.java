package tn.esprit.gateway;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

// La Gateway verifie le jeton ; les roles (ADMIN, ARTISAN...) sont verifies par chaque microservice.
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

	@Bean
	public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
		return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
				.cors(Customizer.withDefaults())
				.authorizeExchange(exchange -> exchange
						.pathMatchers("/actuator/health", "/swagger-ui.html", "/swagger-ui/**", "/webjars/**",
								"/v3/api-docs/**", "/catalogue/v3/api-docs/**", "/catalogue/actuator/health",
								"/notification/v3/api-docs/**", "/notification/actuator/health",
								"/avis/v3/api-docs/**", "/avis/actuator/health").permitAll()
						// lecture publique du catalogue (fiche Catalogue)
						.pathMatchers(HttpMethod.GET, "/catalogue/categories/**", "/catalogue/produits/**").permitAll()
						.pathMatchers("/commun/v3/api-docs/**", "/commun/actuator/health").permitAll()
						.pathMatchers(HttpMethod.GET, "/commun/recherche/**", "/commun/recommandations/produits/**").permitAll()
						// lecture publique des avis et notes ; /api/avis/me et la moderation restent proteges par Avis
						.pathMatchers(HttpMethod.GET, "/api/avis/**", "/api/produits/**", "/api/artisans/**").permitAll()
						.anyExchange().authenticated())
				.oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
				.build();
	}

	// CORS regle une seule fois, ici : le front Angular (autre port) appelle la Gateway.
	@Bean
	public CorsConfigurationSource corsConfigurationSource(
			@Value("${app.cors.allowed-origins:http://localhost:4200}") List<String> origines) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(origines);
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
		config.setExposedHeaders(List.of("Location"));
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", config);
		return source;
	}
}
