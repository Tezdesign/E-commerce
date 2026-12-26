package tn.artisans.commandes.service;

import tn.artisans.commandes.model.Commande;
import tn.artisans.commandes.model.StatutCommande;
import tn.artisans.commandes.repository.CommandeRepository;
import org.junit.jupiter.api.Test;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class PaiementConfirmeEcouteurTest {
    private final CommandeRepository commandes = mock(CommandeRepository.class);
    private final Evenements evenements = mock(Evenements.class);
    private final PaiementConfirmeEcouteur ecouteur = new PaiementConfirmeEcouteur(commandes, evenements);

    private Commande commande(StatutCommande statut) {
        var c = new Commande();
        c.setStatut(statut);
        when(commandes.findById(4L)).thenReturn(Optional.of(c));
        return c;
    }

    private void confirmer(String methode) {
        ecouteur.paiementConfirme(Map.of("commandeId", "4", "methode", methode));
    }

    @Test
    void unVirementConfirmePayeLaCommandeEnAttente() {
        var c = commande(StatutCommande.EN_ATTENTE_PAIEMENT);
        confirmer("VIREMENT");
        confirmer("VIREMENT"); // message reçu deux fois
        assertEquals(StatutCommande.PAYEE, c.getStatut());
        verify(evenements).publier("commande.payee", c);
        verifyNoMoreInteractions(evenements);
    }

    @Test
    void unVirementPourUneCommandeAnnuleeEstRembourse() {
        var c = commande(StatutCommande.ANNULEE);
        confirmer("VIREMENT");
        assertEquals(StatutCommande.ANNULEE, c.getStatut());
        verify(evenements).publier("remboursement.demande", c);
    }

    @Test
    void carteEtEDinarSontIgnores() {
        confirmer("CARTE_BANCAIRE");
        confirmer("E_DINAR");
        verifyNoInteractions(commandes, evenements);
    }
}
