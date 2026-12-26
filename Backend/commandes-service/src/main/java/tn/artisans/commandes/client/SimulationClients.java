package tn.artisans.commandes.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;

/** Réponses fictives en attendant le service Paiement. */
@Configuration
public class SimulationClients {
    @Bean
    PaiementClient paiement(@Value("${simulation.paiement-en-panne}") boolean panne) {
        return (commandeId, clientId, montant, methode, cle) -> !panne;
    }
}
