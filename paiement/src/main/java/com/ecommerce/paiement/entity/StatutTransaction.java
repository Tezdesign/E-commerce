package com.ecommerce.paiement.entity;

/** Cycle de vie d'une transaction de paiement. */
public enum StatutTransaction {
    EN_ATTENTE,
    REUSSIE,
    REFUSEE,
    REMBOURSEE_PARTIELLEMENT,
    REMBOURSEE
}
