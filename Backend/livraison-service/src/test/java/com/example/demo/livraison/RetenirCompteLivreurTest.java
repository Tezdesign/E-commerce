package com.example.demo.livraison;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import com.example.demo.livraison.Domain.Livraison;
import com.example.demo.livraison.Domain.StatutLivraison;
import com.example.demo.livraison.config.RetenirCompteLivreur;
import com.example.demo.livraison.producer.LivraisonProducer;
import com.example.demo.livraison.repository.LivraisonRepository;
import com.example.demo.livraison.repository.LivreurRepository;

class RetenirCompteLivreurTest {

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void lesColisQuiAttendaientSontAnnoncesUneSeuleFois() {
        LivreurRepository livreurs = mock(LivreurRepository.class);
        LivraisonRepository livraisons = mock(LivraisonRepository.class);
        LivraisonProducer producer = mock(LivraisonProducer.class);
        Livraison colis = new Livraison();
        colis.setCommandeId(7L);
        colis.setCodeSuivi("LIV-1");
        when(livreurs.retenirCompteId("livreur2", "id-2")).thenReturn(1, 0);
        when(livraisons.findByStatutAndTourneeLivreurCompteId(StatutLivraison.AFFECTEE, "id-2"))
                .thenReturn(List.of(colis));
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("id-2")
                .claim("preferred_username", "livreur2").build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_LIVREUR"))));
        RetenirCompteLivreur intercepteur = new RetenirCompteLivreur(livreurs, livraisons, producer);

        intercepteur.preHandle(null, null, null);
        intercepteur.preHandle(null, null, null);

        verify(producer, times(1)).prevenirLivreur("LIVREUR_COLIS_AFFECTE", "id-2", 7L, "LIV-1");
    }
}
