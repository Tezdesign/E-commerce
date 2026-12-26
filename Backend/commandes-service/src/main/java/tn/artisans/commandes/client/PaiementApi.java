package tn.artisans.commandes.client;

import feign.RequestInterceptor;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

// I-2 : appel synchrone Commandes -> Paiement, trouvé par son nom dans Eureka
@FeignClient(name = "paiement", configuration = PaiementApi.RelaisJeton.class)
public interface PaiementApi {

    record Demande(String commandeId, String clientId, BigDecimal montant, String methode) {}
    record Transaction(String statut) {}

    @PostMapping("/paiements")
    Transaction payer(@RequestHeader("Idempotency-Key") String cle, @RequestBody Demande demande);

    // Paiement n'accepte que le jeton du client : on relaie celui de la requête en cours
    class RelaisJeton {
        @Bean
        RequestInterceptor jetonDuClient() {
            return requete -> {
                if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt)
                    requete.header("Authorization", "Bearer " + jwt.getToken().getTokenValue());
            };
        }
    }
}
