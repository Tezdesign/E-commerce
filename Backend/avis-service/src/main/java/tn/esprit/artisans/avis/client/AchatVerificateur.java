package tn.esprit.artisans.avis.client;

/**
 * Interaction I-3 : vérifier qu'un client a bien reçu un produit avant d'accepter son avis.
 * Deux implémentations : CommandesVerificateur (OpenFeign) et CommandesSimulees (démonstration).
 *
 * Lève VerificationIndisponibleException si Commandes ne répond pas.
 */
public interface AchatVerificateur {

    VerificationAchat verifier(String clientId, Long produitId);
}
