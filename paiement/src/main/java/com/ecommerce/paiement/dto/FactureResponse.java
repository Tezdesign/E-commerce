package com.ecommerce.paiement.dto;

import com.ecommerce.paiement.entity.Facture;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record FactureResponse(
        Long id,
        String numero,
        Long transactionId,
        String commandeId,
        String clientId,
        BigDecimal montantHT,
        BigDecimal tva,
        BigDecimal montantTTC,
        LocalDateTime dateEmission
) {
    public static FactureResponse de(Facture f) {
        return new FactureResponse(f.getId(), f.getNumero(), f.getTransaction().getId(), f.getCommandeId(),
                f.getClientId(), f.getMontantHT(), f.getTva(), f.getMontantTTC(), f.getDateEmission());
    }
}
