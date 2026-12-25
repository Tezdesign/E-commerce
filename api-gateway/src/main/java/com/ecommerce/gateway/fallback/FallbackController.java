package com.ecommerce.gateway.fallback;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Bonus Circuit Breaker : reponse de repli quand Paiement est indisponible.
 * Pour un paiement, on ne renvoie pas 200 (le client croirait avoir paye) :
 * 503 au format Problem Details, comme le microservice lui-meme.
 */
@Hidden
@RestController
public class FallbackController {

    @RequestMapping("/fallback/paiement")
    public Mono<ResponseEntity<ProblemDetail>> paiementFallback() {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Service Paiement temporairement indisponible. La commande reste en attente de paiement ; "
                        + "reessayez plus tard.");
        pd.setTitle("Service indisponible (repli de la Gateway)");
        pd.setProperty("degraded", true);
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(pd));
    }
}
