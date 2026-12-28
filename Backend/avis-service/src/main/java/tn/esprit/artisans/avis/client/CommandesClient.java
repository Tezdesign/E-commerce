package tn.esprit.artisans.avis.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Chapitre 6 : appel synchrone déclaratif vers Commandes.
 * "commandes-service" est le nom Eureka : l'adresse et l'instance sont choisies par le load balancer.
 * app.commandes.url (vide par défaut) permet de viser une adresse fixe, sans Eureka.
 */
@FeignClient(name = "commandes-service", url = "${app.commandes.url:}", configuration = CommandesFeignConfig.class)
public interface CommandesClient {

    @GetMapping("/commandes/verification-achat")
    VerificationAchat verifierAchat(@RequestParam("clientId") String clientId,
                                    @RequestParam("produitId") Long produitId);
}
