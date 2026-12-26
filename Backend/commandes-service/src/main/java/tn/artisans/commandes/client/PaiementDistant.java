package tn.artisans.commandes.client;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

/** true seulement si l'argent est encaissé ; sinon la commande reste EN_ATTENTE_PAIEMENT. */
@Slf4j @Component @RequiredArgsConstructor
public class PaiementDistant implements PaiementClient {
    private final PaiementApi api;

    @Override
    public boolean payer(Long commandeId, String clientId, BigDecimal montant, String methode, String cleIdempotence) {
        try {
            var demande = new PaiementApi.Demande(String.valueOf(commandeId), clientId, montant, methode);
            return "REUSSIE".equals(api.payer(cleIdempotence, demande).statut());
        } catch (FeignException e) {
            // ponytail: pas de relance. Si la réponse se perd après l'encaissement, la commande reste en attente.
            log.warn("Paiement de la commande {} impossible : {}", commandeId, e.getMessage());
            return false;
        }
    }
}
