package tn.esprit.artisans.avis.config;

import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import tn.esprit.artisans.avis.exception.ResourceNotFoundException;

/**
 * Profil "demo" UNIQUEMENT : remplace Keycloak quand Docker n'est pas disponible.
 * Le service délivre lui-même des jetons, SANS mot de passe, pour quatre comptes de démonstration.
 * Ne jamais activer ce profil ailleurs que sur son propre PC (il n'écoute que sur 127.0.0.1).
 * La clé change à chaque démarrage : ces jetons ne valent rien pour les autres services.
 */
@Configuration
@Profile("demo")
public class DemoConfig {

    /** Mêmes identifiants que dans Backend/keycloak/tunicraft-realm.json. */
    public record Compte(String login, String id, String prenom, String nom, String role) {
    }

    public record Jeton(String jeton) {
    }

    private static final Map<String, Compte> COMPTES = Map.of(
            "client", new Compte("client", "33333333-3333-4333-8333-333333333333", "Client", "Tunis", "CLIENT"),
            "amira", new Compte("amira", "44444444-4444-4444-8444-444444444444", "Amira", "Ben Salah", "CLIENT"),
            "artisan", new Compte("artisan", "22222222-2222-4222-8222-222222222222", "Artisan", "Nabeul", "ARTISAN"),
            "admin", new Compte("admin", "11111111-1111-4111-8111-111111111111", "Admin", "TuniCraft", "ADMIN"));

    @Bean
    RSAKey cleDemo() throws NoSuchAlgorithmException {
        KeyPairGenerator generateur = KeyPairGenerator.getInstance("RSA");
        generateur.initialize(2048);
        var cles = generateur.generateKeyPair();
        return new RSAKey.Builder((RSAPublicKey) cles.getPublic())
                .privateKey((RSAPrivateKey) cles.getPrivate()).keyID("demo").build();
    }

    @Bean
    JwtDecoder jwtDecoder(RSAKey cle) throws Exception {
        return NimbusJwtDecoder.withPublicKey(cle.toRSAPublicKey()).build();
    }

    @Bean
    JwtEncoder jwtEncoder(RSAKey cle) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(cle)));
    }

    @Bean
    @Order(1)
    SecurityFilterChain demoFilterChain(HttpSecurity http) throws Exception {
        return http.securityMatcher("/api/demo/**")
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    @RestController
    @Profile("demo")
    @RequestMapping("/api/demo")
    @Tag(name = "Démo", description = "Connexion sans Keycloak (profil demo seulement)")
    static class DemoController {

        private final JwtEncoder encoder;

        DemoController(JwtEncoder encoder) {
            this.encoder = encoder;
        }

        @GetMapping("/comptes")
        @Operation(summary = "Comptes de démonstration")
        Collection<Compte> comptes() {
            return COMPTES.values().stream().sorted((a, b) -> a.id().compareTo(b.id())).toList();
        }

        @PostMapping("/jeton/{login}")
        @Operation(summary = "Jeton d'un compte de démonstration (valable 8 h)")
        Jeton jeton(@PathVariable String login) {
            Compte c = COMPTES.get(login);
            if (c == null) {
                throw new ResourceNotFoundException("Compte de démonstration inconnu : " + login);
            }
            JwtClaimsSet claims = JwtClaimsSet.builder()
                    .subject(c.id())
                    .claim("preferred_username", c.login())
                    .claim("given_name", c.prenom())
                    .claim("family_name", c.nom())
                    .claim("realm_access", Map.of("roles", List.of(c.role())))
                    .issuedAt(Instant.now())
                    .expiresAt(Instant.now().plus(8, ChronoUnit.HOURS))
                    .build();
            return new Jeton(encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue());
        }
    }
}
