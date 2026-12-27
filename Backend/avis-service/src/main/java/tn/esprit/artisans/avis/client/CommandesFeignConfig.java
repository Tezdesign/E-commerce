package tn.esprit.artisans.avis.client;

import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

import feign.RequestInterceptor;
import feign.Retryer;

/**
 * Réglages du client Feign vers Commandes.
 * Pas de @Configuration : sinon ils s'appliqueraient à tous les clients Feign.
 */
public class CommandesFeignConfig {

    /**
     * Chapitre 8 : Commandes réserve cette route au rôle "service". Avis s'authentifie donc avec son
     * propre compte de service (flux Client Credentials), pas avec le jeton du client.
     */
    @Bean
    RequestInterceptor jetonDeService(ClientRegistrationRepository clients, OAuth2AuthorizedClientService service) {
        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(clients, service);
        var demande = OAuth2AuthorizeRequest.withClientRegistrationId("commandes").principal("avis-service").build();
        return requete -> {
            OAuth2AuthorizedClient client = manager.authorize(demande);
            if (client == null) {
                throw new IllegalStateException("Keycloak n'a pas fourni de jeton de service");
            }
            requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + client.getAccessToken().getTokenValue());
        };
    }

    /** Un seul nouvel essai après 200 ms si la connexion échoue. Sans risque : l'appel est une lecture (GET). */
    @Bean
    Retryer unReessai() {
        return new Retryer.Default(200, 200, 2);
    }
}
