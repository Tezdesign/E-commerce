package com.ecommerce.paiement.exception;

/** La passerelle ne repond pas : 503 Service Unavailable. */
public class PasserelleIndisponibleException extends RuntimeException {
    public PasserelleIndisponibleException(String message) {
        super(message);
    }
}
