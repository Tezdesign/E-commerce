package tn.esprit.artisans.avis.dto;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

/** L'utilisateur qui appelle l'API, lu dans le jeton Keycloak (id = null pour un visiteur). */
public record Lecteur(String id, String nom, boolean admin) {

    private static final Lecteur VISITEUR = new Lecteur(null, null, false);

    public static Lecteur de(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return VISITEUR;
        }
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return new Lecteur(jwt.getSubject(), nomAffiche(jwt), admin);
    }

    /** "Amira B." : prénom et initiale du nom, sinon le nom d'utilisateur. */
    private static String nomAffiche(Jwt jwt) {
        String prenom = jwt.getClaimAsString("given_name");
        String nom = jwt.getClaimAsString("family_name");
        if (prenom == null || prenom.isBlank()) {
            String login = jwt.getClaimAsString("preferred_username");
            return couper(login == null || login.isBlank() ? "Client" : login);
        }
        return couper(nom == null || nom.isBlank() ? prenom : prenom + " " + nom.charAt(0) + ".");
    }

    private static String couper(String texte) {
        return texte.length() <= 100 ? texte : texte.substring(0, 100);
    }
}
