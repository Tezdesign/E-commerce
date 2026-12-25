package com.ecommerce.paiement.dto;

import com.ecommerce.paiement.passerelle.ResultatPasserelle;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Notification envoyee par la passerelle simulee")
public record WebhookRequest(

        @Schema(description = "Reference de la transaction chez la passerelle", example = "SIM-4F2A9C1E",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "referenceExterne est obligatoire")
        String referenceExterne,

        @Schema(description = "Resultat definitif", example = "ACCEPTE",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "resultat est obligatoire")
        ResultatPasserelle resultat
) {
}
