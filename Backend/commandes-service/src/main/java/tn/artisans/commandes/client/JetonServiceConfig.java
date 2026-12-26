package tn.artisans.commandes.client;
import feign.RequestInterceptor;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.client.*;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

// Les appels au Catalogue portent le jeton du compte de service Commandes (flux Client Credentials).
// Pas de @Configuration : sinon ce jeton partirait aussi vers Paiement, qui attend celui du client.
public class JetonServiceConfig {
    @Bean
    RequestInterceptor jetonDeService(ClientRegistrationRepository clients, OAuth2AuthorizedClientService service) {
        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(clients, service);
        var demande = OAuth2AuthorizeRequest.withClientRegistrationId("catalogue").principal("commande-service").build();
        return requete -> requete.header("Authorization",
                "Bearer " + manager.authorize(demande).getAccessToken().getTokenValue());
    }
}
