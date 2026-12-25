package com.ecommerce.paiement.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client OpenFeign vers le microservice Commandes.
 * name = nom du service dans Eureka (propriete paiement.commandes.service-name) :
 * aucune URL ni aucun port ecrit en dur. Spring Cloud LoadBalancer choisit l'instance.
 * configuration = ErrorDecoder propre a ce client (bonus de l'atelier).
 */
@FeignClient(name = "${paiement.commandes.service-name:commandes}", configuration = CommandesFeignConfig.class)
public interface CommandeClient {

    // Chemin exact du controleur de Commandes (a aligner a l'integration)
    @GetMapping("/commandes/{id}")
    CommandeDto findById(@PathVariable("id") String id);
}
