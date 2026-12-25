package com.ecommerce.gateway.loadbalancer;

import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Question 3 : appliquer l'algorithme Random UNIQUEMENT au service "paiement".
 * Les autres services gardent l'algorithme par defaut (Round Robin).
 *
 * Piege a eviter : la classe passee dans "configuration" (RandomLoadBalancerConfiguration)
 * ne doit PAS porter @Configuration ni etre detectee par le scan des composants,
 * sinon son bean s'appliquerait a tous les services.
 *
 * Active seulement avec le profil "random" : sans ce profil, on observe le Round Robin (question 2.b).
 */
@Configuration
@Profile("random")
@LoadBalancerClient(name = "paiement", configuration = RandomLoadBalancerConfiguration.class)
public class PaiementLoadBalancerConfig {
}
