package com.ecommerce.paiement.dto;

import com.ecommerce.paiement.entity.Remboursement;
import com.ecommerce.paiement.entity.StatutRemboursement;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RemboursementResponse(
        Long id,
        Long transactionId,
        BigDecimal montant,
        String motif,
        StatutRemboursement statut,
        LocalDateTime date
) {
    public static RemboursementResponse de(Remboursement r) {
        return new RemboursementResponse(r.getId(), r.getTransaction().getId(), r.getMontant(),
                r.getMotif(), r.getStatut(), r.getDate());
    }
}
