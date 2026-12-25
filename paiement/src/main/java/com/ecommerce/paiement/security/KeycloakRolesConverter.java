package com.ecommerce.paiement.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Transforme les roles Keycloak du jeton en autorites Spring Security.
 * Keycloak range les roles dans :
 *   "realm_access":    { "roles": ["..."] }                          (roles du realm)
 *   "resource_access": { "paiement-service": { "roles": ["ADMIN"] } } (roles du client)
 * Spring Security, lui, attend des autorites "ROLE_ADMIN" pour hasRole('ADMIN').
 * Le nom de l'utilisateur = preferred_username (ex. "cli-010", "ahmed").
 */
public class KeycloakRolesConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<GrantedAuthority> autorites = new HashSet<>();
        ajouterRoles(jwt.getClaimAsMap("realm_access"), autorites);
        Map<String, Object> ressources = jwt.getClaimAsMap("resource_access");
        if (ressources != null) {
            for (Object client : ressources.values()) {
                if (client instanceof Map<?, ?> roles) {
                    ajouterRoles(roles, autorites);
                }
            }
        }
        String nom = jwt.getClaimAsString("preferred_username");
        return new JwtAuthenticationToken(jwt, autorites, nom != null ? nom : jwt.getSubject());
    }

    private static void ajouterRoles(Map<?, ?> conteneur, Set<GrantedAuthority> autorites) {
        if (conteneur == null) {
            return;
        }
        if (conteneur.get("roles") instanceof Collection<?> roles) {
            for (Object role : roles) {
                autorites.add(new SimpleGrantedAuthority("ROLE_" + role.toString().toUpperCase()));
            }
        }
    }
}
