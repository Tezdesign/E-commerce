package com.ecommerce.paiement.security;

import com.ecommerce.paiement.exception.AccesRefuseException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * L'utilisateur vient du jeton, jamais de l'URL ni du corps (slide 21).
 * - ADMIN : agit sur tous les clients.
 * - CLIENT : son identifiant client = son nom Keycloak (ex. "cli-010" -> "CLI-010").
 */
@Component
public class UtilisateurCourant {

    public boolean estAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    public String identifiantClient() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "" : auth.getName().toUpperCase();
    }

    /** 403 si un CLIENT agit pour un autre client. */
    public void verifierClient(String clientId) {
        if (!estAdmin() && (clientId == null || !identifiantClient().equalsIgnoreCase(clientId))) {
            throw new AccesRefuseException("Le jeton de " + identifiantClient()
                    + " ne permet pas d'agir pour le client " + clientId);
        }
    }

    /** Filtre impose : un CLIENT ne liste que ses donnees ; un ADMIN garde le filtre demande. */
    public String filtreClient(String clientIdDemande) {
        return estAdmin() ? clientIdDemande : identifiantClient();
    }
}
