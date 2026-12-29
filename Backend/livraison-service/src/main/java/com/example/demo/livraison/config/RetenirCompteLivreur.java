package com.example.demo.livraison.config;

import com.example.demo.livraison.Domain.StatutLivraison;
import com.example.demo.livraison.producer.LivraisonProducer;
import com.example.demo.livraison.repository.LivraisonRepository;
import com.example.demo.livraison.repository.LivreurRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * À chaque requête d'un livreur, sa fiche retient l'identifiant Keycloak : on pourra le prévenir.
 * La première fois, il reçoit les alertes des colis qui l'attendaient déjà.
 */
@Component
@RequiredArgsConstructor
public class RetenirCompteLivreur implements HandlerInterceptor, WebMvcConfigurer {

    private final LivreurRepository livreurs;
    private final LivraisonRepository livraisons;
    private final LivraisonProducer producer;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jeton
                && jeton.getAuthorities().stream().anyMatch(a -> "ROLE_LIVREUR".equals(a.getAuthority()))) {
            String id = jeton.getToken().getSubject();
            // > 0 seulement la première fois : pas de doublon aux requêtes suivantes
            if (livreurs.retenirCompteId(jeton.getToken().getClaimAsString("preferred_username"), id) > 0) {
                livraisons.findByStatutAndTourneeLivreurCompteId(StatutLivraison.AFFECTEE, id).forEach(l ->
                        producer.prevenirLivreur("LIVREUR_COLIS_AFFECTE", id, l.getCommandeId(), l.getCodeSuivi()));
            }
        }
        return true;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }
}
