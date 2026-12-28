package tn.artisans.commandes.service;
import org.junit.jupiter.api.Test;
import tn.artisans.commandes.client.CatalogueClient;
import tn.artisans.commandes.client.CatalogueClient.Produit;
import tn.artisans.commandes.client.PaiementClient;
import tn.artisans.commandes.repository.CommandeRepository;
import tn.artisans.commandes.dto.ValidationPanier;
import tn.artisans.commandes.model.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CommandeServiceTest {
    @Test
    void rienNEstReserveSiUneLigneManqueDeStock() {
        var paniers = mock(PanierService.class);
        var catalogue = mock(CatalogueClient.class);
        var panier = new Panier();
        panier.getLignes().add(new LigneCommande(null, 1L, "Jarre", BigDecimal.TEN, 1));
        panier.getLignes().add(new LigneCommande(null, 2L, "Couffin", BigDecimal.TEN, 1));
        when(paniers.actif("client")).thenReturn(panier);
        when(catalogue.consulter(1L)).thenReturn(new Produit(1L, "Jarre", BigDecimal.TEN, 5, null));
        when(catalogue.consulter(2L)).thenReturn(new Produit(2L, "Couffin", BigDecimal.TEN, 0, null));
        var service = new CommandeService(null, null, paniers, catalogue, null, null, null);

        assertThrows(ErreurMetier.class, () -> service.valider("client", new ValidationPanier("Tunis", "CARTE", null, null)));

        verify(catalogue, never()).reserver(anyLong(), anyInt());
    }

    @Test
    void annulationRefuseeQuandLeColisEstCollecte() {
        var commandes = mock(CommandeRepository.class);
        var c = new Commande();
        c.setId(5L);
        c.setClientId("client");
        c.setStatut(StatutCommande.PAYEE);
        when(commandes.findById(5L)).thenReturn(Optional.of(c));
        var evenements = mock(Evenements.class);
        var service = new CommandeService(commandes, null, null, null, null, null, evenements);
        var collecte = new Evenements(null, commandes);

        collecte.colisCollecte(Map.of("commandeId", 5));

        assertThrows(ErreurMetier.class, () -> service.annuler("client", 5L));
        assertEquals(StatutCommande.PAYEE, c.getStatut());
        verify(evenements, never()).publier(anyString(), any());
    }

    @Test
    void payerNeChangeQuUneCommandeEnAttente() {
        var commandes = mock(CommandeRepository.class);
        var paiement = mock(PaiementClient.class);
        var evenements = mock(Evenements.class);
        var c = new Commande();
        c.setId(4L);
        c.setClientId("client");
        c.setMontantTotal(BigDecimal.TEN);
        when(commandes.findById(4L)).thenReturn(Optional.of(c));
        when(commandes.save(c)).thenReturn(c);
        when(paiement.payer(eq(4L), eq("client"), eq(BigDecimal.TEN), eq("E_DINAR"), startsWith("commande-4-")))
                .thenReturn(false, true);
        var service = new CommandeService(commandes, null, null, null, paiement, null, evenements);

        assertEquals(StatutCommande.EN_ATTENTE_PAIEMENT, service.payer("client", 4L, "E_DINAR").getStatut()); // refusé
        assertEquals(StatutCommande.PAYEE, service.payer("client", 4L, "E_DINAR").getStatut());
        assertThrows(ErreurMetier.class, () -> service.payer("client", 4L, "E_DINAR")); // déjà payée
        assertThrows(ErreurMetier.class, () -> service.payer("autre", 4L, "E_DINAR"));  // pas la sienne
        verify(evenements, times(1)).publier("commande.payee", c);
    }
}
