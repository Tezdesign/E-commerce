package tn.artisans.commandes.service;

import tn.artisans.commandes.model.StatutCommande;
import tn.artisans.commandes.repository.CommandeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import java.util.Map;

/**
 * Un virement est confirmé après la commande : Paiement l'annonce (paiement.confirme).
 * Carte et E-dinar sont ignorés, CommandeService marque déjà la commande payée pendant l'appel.
 */
@Component @RequiredArgsConstructor
public class PaiementConfirmeEcouteur {
    private static final String FILE = "commandes.paiement-confirme";
    private final CommandeRepository commandes;
    private final Evenements evenements;

    @RabbitListener(queues = FILE)
    public void paiementConfirme(Map<String, Object> message) {
        String id = String.valueOf(message.get("commandeId"));
        // Un identifiant non numérique ferait échouer le message en boucle
        if (!"VIREMENT".equals(message.get("methode")) || !id.matches("\\d+")) return;
        commandes.findById(Long.valueOf(id)).ifPresent(c -> {
            if (c.getStatut() == StatutCommande.EN_ATTENTE_PAIEMENT) {
                c.setStatut(StatutCommande.PAYEE);
                commandes.save(c);
                evenements.publier("commande.payee", c);
            } else if (c.getStatut() == StatutCommande.ANNULEE) {
                // L'argent arrive pour une commande annulée : Paiement doit le rendre.
                // Pas « commande.annulee » : le Catalogue rendrait le stock une 2e fois.
                evenements.publier("remboursement.demande", c);
            }
        });
    }

    @Bean static TopicExchange echangePaiements() { return new TopicExchange("paiements.events"); }
    @Bean static Queue filePaiement() { return new Queue(FILE, true); }
    @Bean static Binding liaisonPaiement() {
        return BindingBuilder.bind(filePaiement()).to(echangePaiements()).with("paiement.confirme");
    }
}
