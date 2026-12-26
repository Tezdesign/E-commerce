package com.ecommerce.paiement.exception;

/** Requete mal formee du point de vue metier : 400 Bad Request. */
public class RequeteInvalideException extends RuntimeException {
    public RequeteInvalideException(String message) {
        super(message);
    }
}
