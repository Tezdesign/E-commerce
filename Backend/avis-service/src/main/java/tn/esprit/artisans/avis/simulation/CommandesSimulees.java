package tn.esprit.artisans.avis.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import tn.esprit.artisans.avis.client.AchatVerificateur;
import tn.esprit.artisans.avis.client.VerificationAchat;
import tn.esprit.artisans.avis.exception.VerificationIndisponibleException;

/**
 * Joue le rôle de Commandes tant que ce service n'est pas lancé à côté d'Avis.
 * Retient en mémoire quels clients ont reçu quels produits, et sait simuler une panne.
 * Remplacé par CommandesVerificateur (OpenFeign) avec app.commandes.simulation=false.
 */
@Component
@ConditionalOnProperty(name = "app.commandes.simulation", havingValue = "true")
public class CommandesSimulees implements AchatVerificateur {

    public record Achat(String clientId, Long produitId, Long commandeId) {
    }

    private record Cle(String clientId, Long produitId) {
    }

    private final Map<Cle, Long> livraisons = new ConcurrentHashMap<>();
    private final AtomicLong numeroCommande = new AtomicLong(1000);
    private volatile boolean enPanne;

    @Override
    public VerificationAchat verifier(String clientId, Long produitId) {
        if (enPanne) {
            throw new VerificationIndisponibleException(new IllegalStateException("panne simulée de Commandes"));
        }
        Long commandeId = livraisons.get(new Cle(clientId, produitId));
        return new VerificationAchat(commandeId != null, commandeId);
    }

    /** Enregistre une commande livrée (sans effet si le client a déjà reçu ce produit). */
    public Achat livrer(String clientId, Long produitId) {
        Long commandeId = livraisons.computeIfAbsent(new Cle(clientId, produitId),
                cle -> numeroCommande.incrementAndGet());
        return new Achat(clientId, produitId, commandeId);
    }

    public List<Achat> achats() {
        List<Achat> achats = new ArrayList<>();
        livraisons.forEach((cle, commandeId) -> achats.add(new Achat(cle.clientId(), cle.produitId(), commandeId)));
        achats.sort((a, b) -> b.commandeId().compareTo(a.commandeId()));
        return achats;
    }

    public boolean estEnPanne() {
        return enPanne;
    }

    public void setEnPanne(boolean enPanne) {
        this.enPanne = enPanne;
    }
}
