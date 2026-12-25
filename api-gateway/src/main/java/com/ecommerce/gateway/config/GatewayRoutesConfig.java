package com.ecommerce.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Methode 1 de l'atelier : routes declarees en Java (RouteLocator).
 * Chaque bean n'est actif qu'avec son profil, pour ne pas entrer en conflit avec
 * les routes de application.properties (Methode 2, actives par defaut).
 * order(-1) : ces routes passent avant celles du fichier de proprietes.
 *
 * Activer : VM option -Dspring.profiles.active=statique   (ou dynamique-java)
 */
@Configuration
public class GatewayRoutesConfig {

    /** Partie 2 - configuration STATIQUE : adresse ecrite en dur, Eureka n'est pas utilise. */
    @Bean
    @Profile("statique")
    public RouteLocator routesStatiques(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("PAIEMENT-STATIQUE", r -> r.order(-1)
                        .path("/paiements/**", "/factures/**")
                        .uri("http://localhost:8084"))
                .build();
    }

    /** Partie 3 - configuration DYNAMIQUE en Java : lb:// = Eureka + load balancing. */
    @Bean
    @Profile("dynamique-java")
    public RouteLocator routesDynamiques(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("PAIEMENT-DYNAMIQUE-JAVA", r -> r.order(-1)
                        .path("/paiements/**", "/factures/**")
                        .uri("lb://paiement"))
                .build();
    }
}
