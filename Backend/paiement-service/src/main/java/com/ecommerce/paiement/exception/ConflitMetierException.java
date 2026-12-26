package com.ecommerce.paiement.exception;

/** Requete valide mais en conflit avec l'etat actuel des donnees : 409 Conflict. */
public class ConflitMetierException extends RuntimeException {
    public ConflitMetierException(String message) {
        super(message);
    }
}
