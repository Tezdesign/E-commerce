package tn.esprit.artisans.avis.client;

/** Réponse de Commandes : le client a-t-il reçu ce produit, et dans quelle commande ? */
public record VerificationAchat(boolean achatConfirme, Long commandeId) {
}
