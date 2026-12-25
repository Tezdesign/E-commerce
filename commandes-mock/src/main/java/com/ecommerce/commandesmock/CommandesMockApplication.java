package com.ecommerce.commandesmock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Service Commandes SIMULE (donnees en memoire), uniquement pour tester l'appel OpenFeign
 * Paiement -> Commandes avant l'integration avec le vrai microservice Commandes.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class CommandesMockApplication {

    public static void main(String[] args) {
        SpringApplication.run(CommandesMockApplication.class, args);
    }
}
