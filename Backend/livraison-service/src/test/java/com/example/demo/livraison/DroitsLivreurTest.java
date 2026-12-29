package com.example.demo.livraison;

import com.example.demo.livraison.Domain.Livraison;
import com.example.demo.livraison.Domain.Livreur;
import com.example.demo.livraison.Domain.StatutLivreur;
import com.example.demo.livraison.Domain.Tournee;
import com.example.demo.livraison.controller.LivraisonController;
import com.example.demo.livraison.controller.LivreureController;
import com.example.demo.livraison.controller.TourneeController;
import com.example.demo.livraison.service.InterfaceTourneeService;
import com.example.demo.livraison.service.interfaceLivreson;
import com.example.demo.livraison.service.interfaceLivreurService;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/** Chaque livreur n'agit que sur les siennes ; l'admin garde tous les droits. */
class DroitsLivreurTest {

    private final interfaceLivreurService livreurs = mock(interfaceLivreurService.class);
    private final InterfaceTourneeService tournees = mock(InterfaceTourneeService.class);
    private final interfaceLivreson livraisons = mock(interfaceLivreson.class);

    private static JwtAuthenticationToken jeton(String compte, String role) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").claim("preferred_username", compte).build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void chacunSesTourneesEtSesLivraisons() {
        Livreur moi = new Livreur();
        moi.setCompte(" livreur ");
        Tournee tournee = new Tournee();
        tournee.setLivreur(moi);
        Livraison livraison = new Livraison();
        livraison.setTournee(tournee);
        when(livreurs.findById(1L)).thenReturn(moi);
        when(tournees.findById(1L)).thenReturn(tournee);
        when(livraisons.findById(1L)).thenReturn(livraison);
        when(livraisons.findById(2L)).thenReturn(new Livraison()); // pas encore affectée

        LivreureController fiches = new LivreureController(livreurs);
        TourneeController t = new TourneeController(tournees);
        LivraisonController l = new LivraisonController(livraisons);
        List<Consumer<JwtAuthenticationToken>> gestes = List.of(
                j -> fiches.changerStatut(1L, StatutLivreur.HORS_SERVICE, j),
                j -> t.demarrer(1L, j),
                j -> t.terminer(1L, j),
                j -> l.collecter(1L, j),
                j -> l.demarrer(1L, j),
                j -> l.confirmer(1L, "000000", j),
                j -> l.echec(1L, j));

        for (var geste : gestes) {
            assertThrows(AccessDeniedException.class, () -> geste.accept(jeton("autre", "LIVREUR")));
        }
        verify(tournees, never()).demarrer(1L);
        verify(livraisons, never()).collecter(1L);
        for (var geste : gestes) {
            geste.accept(jeton("livreur", "LIVREUR"));
            geste.accept(jeton("admin", "ADMIN"));
        }
        verify(livraisons, times(2)).collecter(1L);
        assertThrows(AccessDeniedException.class, () -> l.collecter(2L, jeton("livreur", "LIVREUR")));
    }
}
