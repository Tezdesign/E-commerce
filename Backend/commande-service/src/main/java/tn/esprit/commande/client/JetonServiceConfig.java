package tn.esprit.commande.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.*;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

// Chaque appel Feign porte le jeton du compte de service Commandes (flux Client Credentials)
@Configuration
public class JetonServiceConfig {

	@Bean
	RequestInterceptor jetonDeService(ClientRegistrationRepository clients, OAuth2AuthorizedClientService service) {
		var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(clients, service);
		var demande = OAuth2AuthorizeRequest.withClientRegistrationId("catalogue").principal("commande-service").build();
		return requete -> requete.header("Authorization",
				"Bearer " + manager.authorize(demande).getAccessToken().getTokenValue());
	}
}
