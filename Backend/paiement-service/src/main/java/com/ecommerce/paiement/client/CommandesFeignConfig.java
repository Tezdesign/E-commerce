package com.ecommerce.paiement.client;

import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Configuration propre au client CommandeClient (pas de @Configuration :
 * sinon l'ErrorDecoder s'appliquerait a tous les clients Feign).
 */
public class CommandesFeignConfig {

    @Bean
    public ErrorDecoder commandesErrorDecoder() {
        return new CommandesErrorDecoder();
    }

    /**
     * Relais du jeton : l'appel a Commandes porte le meme jeton que la requete recue par Paiement.
     * Indispensable quand Commandes sera lui aussi securise par Keycloak.
     */
    @Bean
    public RequestInterceptor relaisJeton() {
        return template -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth instanceof JwtAuthenticationToken jwt) {
                template.header("Authorization", "Bearer " + jwt.getToken().getTokenValue());
            }
        };
    }
}
