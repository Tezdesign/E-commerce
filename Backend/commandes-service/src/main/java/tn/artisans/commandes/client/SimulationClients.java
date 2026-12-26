package tn.artisans.commandes.client;

import tn.artisans.commandes.service.ErreurMetier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import java.math.BigDecimal;

/** Réponses fictives en attendant les services des autres membres. */
@Configuration
public class SimulationClients {
    private static final String[] NOMS = {"Jarre de Nabeul", "Margoum de Kairouan", "Chéchia traditionnelle",
        "Cage de Sidi Bou Saïd", "Planche en bois d’olivier", "Couffin en halfa"};
    private static final int[] PRIX = {45, 180, 30, 60, 35, 25};

    @Bean
    CatalogueClient catalogue(@Value("${simulation.catalogue-en-panne}") boolean panne) {
        return new CatalogueClient() {
            public Produit consulter(Long id) {
                if (panne) throw new ErreurMetier(HttpStatus.SERVICE_UNAVAILABLE, "Catalogue indisponible");
                if (id < 1 || id > NOMS.length) throw new ErreurMetier(HttpStatus.NOT_FOUND, "Produit inconnu");
                int i = id.intValue() - 1;
                return new Produit(id, NOMS[i], BigDecimal.valueOf(PRIX[i]), 10);
            }
            public void reserver(Long id, int quantite) {
                if (quantite > consulter(id).stock()) throw new ErreurMetier(HttpStatus.CONFLICT, "Stock insuffisant");
            }
        };
    }

    @Bean
    PaiementClient paiement(@Value("${simulation.paiement-en-panne}") boolean panne) {
        return (commandeId, clientId, montant, methode, cle) -> !panne;
    }
}
