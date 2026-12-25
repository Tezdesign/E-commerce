package com.ecommerce.paiement.service;

import com.ecommerce.paiement.dto.TransactionResponse;

/**
 * Resultat de POST /paiements.
 * cree = true  : nouvelle transaction (201 Created)
 * cree = false : meme cle d'idempotence deja traitee, transaction existante renvoyee (200 OK)
 */
public record ResultatEncaissement(TransactionResponse transaction, boolean cree) {
}
