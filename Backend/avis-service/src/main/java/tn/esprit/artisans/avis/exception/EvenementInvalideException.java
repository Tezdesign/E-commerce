package tn.esprit.artisans.avis.exception;

/** Événement incomplet (produitId ou date manquants) : inutile de le retraiter. */
public class EvenementInvalideException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public EvenementInvalideException(String message) {
        super(message);
    }
}
