package tn.esprit.artisans.avis.exception;

/** Utilisateur connecté, mais pas autorisé à faire cette action (403). */
public class AccesInterditException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AccesInterditException(String message) {
        super(message);
    }
}
