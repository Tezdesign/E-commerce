package com.ecommerce.paiement.exception;

/** L'appelant n'a pas le droit d'agir sur cette ressource (ex. commande d'un autre client) : 403. */
public class AccesRefuseException extends RuntimeException {
    public AccesRefuseException(String message) {
        super(message);
    }
}
