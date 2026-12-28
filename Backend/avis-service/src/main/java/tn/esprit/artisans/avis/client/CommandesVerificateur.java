package tn.esprit.artisans.avis.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;

import tn.esprit.artisans.avis.exception.VerificationIndisponibleException;

/**
 * Vérification réelle auprès de Commandes, protégée par un circuit breaker :
 * après plusieurs échecs, Avis cesse d'appeler Commandes pendant 10 s et répond 503 tout de suite.
 * On refuse plutôt que d'accepter un avis non vérifié ; lire les avis reste possible.
 */
@Component
@ConditionalOnProperty(name = "app.commandes.simulation", havingValue = "false")
public class CommandesVerificateur implements AchatVerificateur {

    private static final Logger log = LoggerFactory.getLogger(CommandesVerificateur.class);

    private final CommandesClient client;
    private final CircuitBreaker circuitBreaker;

    public CommandesVerificateur(CommandesClient client, CircuitBreakerFactory<?, ?> factory) {
        this.client = client;
        this.circuitBreaker = factory.create("commandes");
    }

    @Override
    public VerificationAchat verifier(String clientId, Long produitId) {
        return circuitBreaker.run(() -> client.verifierAchat(clientId, produitId), erreur -> {
            log.warn("Commandes injoignable, avis refusé temporairement : {}", erreur.toString());
            throw new VerificationIndisponibleException(erreur);
        });
    }
}
