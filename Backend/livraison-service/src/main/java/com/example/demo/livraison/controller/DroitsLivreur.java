package com.example.demo.livraison.controller;

import com.example.demo.livraison.Domain.Livreur;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Un livreur n'agit que sur sa fiche, ses tournées et ses livraisons ; l'admin sur toutes. */
final class DroitsLivreur {

    static void verifier(JwtAuthenticationToken jeton, Livreur livreur) {
        boolean admin = jeton.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        String compte = jeton.getToken().getClaimAsString("preferred_username");
        if (!admin && (compte == null || livreur == null || !compte.equalsIgnoreCase(livreur.getCompte()))) {
            throw new AccessDeniedException("Un livreur n'agit que sur ses propres tournées et livraisons");
        }
    }
}
