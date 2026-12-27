package tn.esprit.artisans.avis.exception;

/** Commandes ne répond pas : l'achat ne peut pas être vérifié, l'avis est refusé temporairement (503). */
public class VerificationIndisponibleException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public VerificationIndisponibleException(Throwable cause) {
        super("Vérification de l'achat impossible pour le moment, réessayez dans quelques instants", cause);
    }
}
