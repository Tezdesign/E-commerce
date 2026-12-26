package com.ecommerce.paiement.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI paiementOpenApi(@Value("${server.port:8084}") int port) {
        return new OpenAPI()
                // Bouton "Authorize" : coller un jeton Keycloak (sans le mot Bearer)
                .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Jeton d'acces Keycloak, realm tunicraft")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .info(new Info()
                        .title("TuniCraft - API Paiement (microservice)")
                        .version("1.0.0")
                        .description("""
                                Microservice Paiement de la plateforme TuniCraft (artisans tunisiens).
                                Capacite metier : encaisser, rembourser et facturer.
                                Passerelle simulee : aucune donnee bancaire n'est traitee.
                                Regles de la simulation : montant > 5000 TND refuse ; VIREMENT reste EN_ATTENTE
                                jusqu'au webhook ; sinon accepte. Montants en TND, TTC, TVA 19 %.
                                Les erreurs suivent le format Problem Details (application/problem+json).""")
                        .contact(new Contact().name("Tasnim Tlili - Groupe Digital Innovators")))
                // "Try it out" passe par l'API Gateway par defaut ; "Direct" appelle le service sans la Gateway
                .servers(List.of(
                        new Server().url("http://localhost:8085").description("Via l'API Gateway"),
                        new Server().url("http://localhost:" + port).description("Direct (sans Gateway)")));
    }
}
