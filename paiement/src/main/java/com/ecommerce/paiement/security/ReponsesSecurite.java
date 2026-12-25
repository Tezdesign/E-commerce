package com.ecommerce.paiement.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 401 et 403 renvoyes par la chaine de filtres de securite, au meme format Problem Details
 * que le reste de l'API (au lieu d'une reponse vide).
 */
public class ReponsesSecurite implements AuthenticationEntryPoint, AccessDeniedHandler {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException ex) throws IOException {
        response.setHeader("WWW-Authenticate", "Bearer");
        ecrire(response, 401, "Non authentifie",
                "Jeton absent, invalide ou expire. Obtenez un jeton aupres de Keycloak (realm tunicraft).",
                request.getRequestURI());
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException ex) throws IOException {
        ecrire(response, 403, "Acces refuse",
                "Votre role ne permet pas cette operation.", request.getRequestURI());
    }

    private static void ecrire(HttpServletResponse response, int statut, String titre, String detail,
                               String instance) throws IOException {
        response.setStatus(statut);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + titre + "\",\"status\":" + statut
                + ",\"detail\":\"" + detail + "\",\"instance\":\"" + instance + "\"}");
    }
}
