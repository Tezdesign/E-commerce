package com.ecommerce.paiement.client;

import com.ecommerce.paiement.exception.ConflitMetierException;
import com.ecommerce.paiement.exception.RessourceIntrouvableException;
import com.ecommerce.paiement.exception.ServiceDistantIndisponibleException;
import feign.Response;
import feign.codec.ErrorDecoder;

/**
 * Bonus de l'atelier : ErrorDecoder personnalise.
 * Transforme les reponses d'erreur de Commandes en exceptions metier du Paiement,
 * traduites ensuite en Problem Details par GlobalExceptionHandler.
 */
public class CommandesErrorDecoder implements ErrorDecoder {

    private final ErrorDecoder parDefaut = new Default();

    @Override
    public Exception decode(String methodKey, Response response) {
        int statut = response.status();
        if (statut == 404) {
            return new RessourceIntrouvableException("Commande introuvable dans le service Commandes ("
                    + response.request().url() + ")");
        }
        if (statut == 409) {
            return new ConflitMetierException("Le service Commandes signale un conflit sur cette commande");
        }
        if (statut == 503 || statut >= 500) {
            // 503 aussi quand aucune instance de Commandes n'est enregistree dans Eureka
            return new ServiceDistantIndisponibleException("Le service Commandes ne repond pas (HTTP " + statut
                    + "). La commande reste en attente de paiement ; reessayez plus tard.");
        }
        return parDefaut.decode(methodKey, response);
    }
}
