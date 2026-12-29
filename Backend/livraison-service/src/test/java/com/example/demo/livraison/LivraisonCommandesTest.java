package com.example.demo.livraison;

import com.example.demo.livraison.Domain.Livraison;
import com.example.demo.livraison.Domain.Livreur;
import com.example.demo.livraison.Domain.StatutLivraison;
import com.example.demo.livraison.Domain.StatutTournee;
import com.example.demo.livraison.Domain.Tournee;
import com.example.demo.livraison.common.exception.ResourceNotFoundException;
import com.example.demo.livraison.producer.LivraisonProducer;
import com.example.demo.livraison.repository.LivraisonRepository;
import com.example.demo.livraison.service.impl.LivraisonServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Liaison avec Commandes : création, annulation, collecte, code réservé au client. */
class LivraisonCommandesTest {

    private final LivraisonRepository repository = mock(LivraisonRepository.class);
    private final LivraisonProducer producer = mock(LivraisonProducer.class);
    private final LivraisonServiceImpl service = new LivraisonServiceImpl(repository, null, producer);

    private Livraison enregistree(StatutLivraison statut) {
        Livraison l = new Livraison();
        l.setId(1L);
        l.setCommandeId(7L);
        l.setClientId("client");
        l.setStatut(statut);
        when(repository.findById(1L)).thenReturn(Optional.of(l));
        when(repository.findByCommandeId(7L)).thenReturn(Optional.of(l));
        when(repository.save(l)).thenReturn(l);
        return l;
    }

    @Test
    void uneCommandePayeeCreeUneSeuleLivraison() {
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
        service.creerDepuisCommande(7L, "client", "Tunis", "Amal", null, "Atelier Nabeul");

        ArgumentCaptor<Livraison> creee = ArgumentCaptor.forClass(Livraison.class);
        verify(repository).save(creee.capture());
        assertEquals(StatutLivraison.A_AFFECTER, creee.getValue().getStatut());
        assertEquals("À compléter", creee.getValue().getDestinataireTelephone());
        assertEquals("Atelier Nabeul", creee.getValue().getAdresseCollecte());
        assertTrue(creee.getValue().getCodeConfirmation().matches("\\d{6}"));

        when(repository.existsByCommandeId(7L)).thenReturn(true); // même message reçu deux fois
        service.creerDepuisCommande(7L, "client", "Tunis", "Amal", null, "Atelier Nabeul");
        verify(repository, times(1)).save(any());
    }

    @Test
    void lAnnulationNeToucheePasUnColisCollecte() {
        Livraison affectee = enregistree(StatutLivraison.AFFECTEE);
        service.annulerDepuisCommande(7L);
        assertEquals(StatutLivraison.ANNULEE, affectee.getStatut());

        Livraison collectee = enregistree(StatutLivraison.COLLECTEE);
        service.annulerDepuisCommande(7L);
        assertEquals(StatutLivraison.COLLECTEE, collectee.getStatut());
    }

    @Test
    void laCollectePrevientCommandes() {
        enregistree(StatutLivraison.AFFECTEE);
        service.collecter(1L);
        verify(producer).publierColisCollecte(7L);
    }

    @Test
    void leLivreurEstPrevenuDeLAnnulationDeSonColis() {
        Livreur livreur = new Livreur();
        livreur.setCompte("livreur");
        ReflectionTestUtils.setField(livreur, "compteId", "id-livreur");
        Tournee tournee = new Tournee();
        tournee.setLivreur(livreur);
        Livraison colis = enregistree(StatutLivraison.AFFECTEE);
        colis.setTournee(tournee);
        service.annulerDepuisCommande(7L);
        verify(producer).prevenirLivreur(eq("LIVREUR_COLIS_ANNULE"), eq("id-livreur"), eq(7L), any());

        livreur.setCompte("autre"); // la fiche change de compte : l'ancien identifiant est oublié
        assertNull(livreur.getCompteId());
    }

    @Test
    void leDepartDuColisEstAnnonce() {
        Tournee tournee = new Tournee();
        tournee.setStatut(StatutTournee.EN_COURS);
        enregistree(StatutLivraison.COLLECTEE).setTournee(tournee);
        service.demarrer(1L);
        verify(producer).publierLivraisonDemarree(7L);
    }

    @Test
    void seulLeClientDeLaCommandeObtientSaLivraison() {
        enregistree(StatutLivraison.EN_COURS);
        assertEquals(7L, service.pourLeClient(7L, "client").getCommandeId());
        assertThrows(ResourceNotFoundException.class, () -> service.pourLeClient(7L, "un autre"));
    }
}
