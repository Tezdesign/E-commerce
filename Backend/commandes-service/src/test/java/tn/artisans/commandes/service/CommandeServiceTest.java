package tn.artisans.commandes.service;
import org.junit.jupiter.api.Test;
import tn.artisans.commandes.client.CatalogueClient;
import tn.artisans.commandes.client.CatalogueClient.Produit;
import tn.artisans.commandes.dto.ValidationPanier;
import tn.artisans.commandes.model.*;
import java.math.BigDecimal;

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
        when(catalogue.consulter(1L)).thenReturn(new Produit(1L, "Jarre", BigDecimal.TEN, 5));
        when(catalogue.consulter(2L)).thenReturn(new Produit(2L, "Couffin", BigDecimal.TEN, 0));
        var service = new CommandeService(null, null, paniers, catalogue, null, null, null);

        assertThrows(ErreurMetier.class, () -> service.valider("client", new ValidationPanier("Tunis", "CARTE")));

        verify(catalogue, never()).reserver(anyLong(), anyInt());
    }
}
