package tn.esprit.artisans.avis.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/** Chapitre 2 : documentation OpenAPI. Le bouton "Authorize" de Swagger UI accepte un jeton Keycloak. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI avisOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Avis Service")
                        .version("1.0.0")
                        .description("Avis des clients sur les produits reçus, notes moyennes, "
                                + "signalements et modération."))
                .components(new Components().addSecuritySchemes("keycloak",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("keycloak"));
    }
}
