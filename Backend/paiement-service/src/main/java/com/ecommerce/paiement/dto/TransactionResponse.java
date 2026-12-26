package com.ecommerce.paiement.dto;

import com.ecommerce.paiement.entity.MethodePaiement;
import com.ecommerce.paiement.entity.StatutTransaction;
import com.ecommerce.paiement.entity.Transaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long id,
        String commandeId,
        String clientId,
        BigDecimal montant,
        String devise,
        MethodePaiement methode,
        StatutTransaction statut,
        String referenceExterne,
        String cleIdempotence,
        LocalDateTime dateCreation
) {
    public static TransactionResponse de(Transaction t) {
        return new TransactionResponse(t.getId(), t.getCommandeId(), t.getClientId(), t.getMontant(),
                t.getDevise(), t.getMethode(), t.getStatut(), t.getReferenceExterne(),
                t.getCleIdempotence(), t.getDateCreation());
    }
}
