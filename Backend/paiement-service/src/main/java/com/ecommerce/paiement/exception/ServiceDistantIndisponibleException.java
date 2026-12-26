package com.ecommerce.paiement.exception;

/** Un microservice appele (Commandes) est arrete, absent d'Eureka ou en erreur : 503. */
public class ServiceDistantIndisponibleException extends RuntimeException {
    public ServiceDistantIndisponibleException(String message) {
        super(message);
    }
}
