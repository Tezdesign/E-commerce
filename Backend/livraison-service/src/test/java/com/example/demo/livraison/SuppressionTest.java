package com.example.demo.livraison;

import com.example.demo.livraison.Domain.*;
import com.example.demo.livraison.common.exception.ConflictException;
import com.example.demo.livraison.repository.LivraisonRepository;
import com.example.demo.livraison.repository.LivreurRepository;
import com.example.demo.livraison.repository.TourneeRepository;
import com.example.demo.livraison.service.impl.LivreureServiceImpl;
import com.example.demo.livraison.service.impl.TourneeServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SuppressionTest {

    private final TourneeRepository tournees = mock(TourneeRepository.class);
    private final LivreurRepository livreurs = mock(LivreurRepository.class);
    private final LivraisonRepository livraisons = mock(LivraisonRepository.class);

    @Test
    void supprimerUneTourneeRemetSesColisAAffecter() {
        Tournee tournee = new Tournee();
        tournee.setStatut(StatutTournee.PLANIFIEE);
        when(tournees.findById(1L)).thenReturn(Optional.of(tournee));
        Livraison colis = new Livraison();
        colis.setTourneeId(1L);
        colis.setStatut(StatutLivraison.AFFECTEE);
        when(livraisons.findByTourneeId(1L)).thenReturn(List.of(colis));
        TourneeServiceImpl service = new TourneeServiceImpl(tournees, livreurs, livraisons);

        when(livraisons.existsByTourneeIdAndStatutIn(eq(1L), any())).thenReturn(true); // un colis déjà collecté
        assertThrows(ConflictException.class, () -> service.delete(1L));
        verify(tournees, never()).delete(tournee);

        when(livraisons.existsByTourneeIdAndStatutIn(eq(1L), any())).thenReturn(false);
        service.delete(1L);
        assertNull(colis.getTourneeId());
        assertEquals(StatutLivraison.A_AFFECTER, colis.getStatut());
        verify(tournees).delete(tournee);
    }

    @Test
    void unLivreurAvecDesTourneesResteEnBase() {
        Livreur livreur = new Livreur();
        when(livreurs.findById(1L)).thenReturn(Optional.of(livreur));
        when(tournees.findByLivreurId(1L)).thenReturn(List.of(new Tournee()));
        LivreureServiceImpl service = new LivreureServiceImpl(livreurs, tournees);

        assertThrows(ConflictException.class, () -> service.delete(1L));
        verify(livreurs, never()).delete(livreur);

        when(tournees.findByLivreurId(1L)).thenReturn(List.of());
        service.delete(1L);
        verify(livreurs).delete(livreur);
    }
}
