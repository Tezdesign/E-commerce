package com.ecommerce.paiement.dto;

import com.ecommerce.paiement.entity.MethodePaiement;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * Corps de POST /paiements.
 * clientId est dans le corps tant que Keycloak n'est pas branche ;
 * ensuite il sera lu dans le jeton JWT, jamais dans le corps ni dans l'URL.
 */
@Schema(description = "Demande d'encaissement d'une commande")
public record PaiementRequest(

        @Schema(description = "Identifiant de la commande (service Commandes)", example = "CMD-1001",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "commandeId est obligatoire")
        @Size(max = 50, message = "commandeId ne doit pas depasser 50 caracteres")
        String commandeId,

        @Schema(description = "Identifiant du client (sera lu dans le jeton Keycloak)", example = "CLI-001",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "clientId est obligatoire")
        @Size(max = 50, message = "clientId ne doit pas depasser 50 caracteres")
        String clientId,

        @Schema(description = "Montant TTC en TND (3 decimales maximum)", example = "119.000",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "montant est obligatoire")
        @Positive(message = "montant doit etre superieur a 0")
        @Digits(integer = 9, fraction = 3, message = "montant : 9 chiffres avant la virgule et 3 apres au maximum")
        BigDecimal montant,

        @Schema(description = "Moyen de paiement", example = "CARTE_BANCAIRE",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "methode est obligatoire")
        MethodePaiement methode
) {
}
