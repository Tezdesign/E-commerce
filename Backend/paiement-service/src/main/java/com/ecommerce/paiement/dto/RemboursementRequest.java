package com.ecommerce.paiement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

@Schema(description = "Demande de remboursement total ou partiel")
public record RemboursementRequest(

        @Schema(description = "Montant a rembourser en TND", example = "40.000",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "montant est obligatoire")
        @Positive(message = "montant doit etre superieur a 0")
        @Digits(integer = 9, fraction = 3, message = "montant : 9 chiffres avant la virgule et 3 apres au maximum")
        BigDecimal montant,

        @Schema(description = "Raison du remboursement", example = "Un article retire de la commande",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "motif est obligatoire")
        @Size(max = 255, message = "motif ne doit pas depasser 255 caracteres")
        String motif
) {
}
