package tn.esprit.artisans.notification.exception;

/** Événement incomplet (identifiant, type ou destinataire manquant) : inutile de le retraiter. */
public class EvenementInvalideException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public EvenementInvalideException(String message) {
        super(message);
    }
}
