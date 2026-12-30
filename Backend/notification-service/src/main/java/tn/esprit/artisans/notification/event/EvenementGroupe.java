package tn.esprit.artisans.notification.event;

import java.util.List;

/**
 * Format des événements retenu par le groupe (fiche de conception du service intelligence).
 * Il n'a pas de champ "type" : le type est donné par la clé de routage (ex. commande.payee).
 *
 * Seuls les champs utiles à Notifications sont lus, les autres (lignes, occurredAt...) sont ignorés.
 * clientId est absent de commande.annulee et de livraison.terminee : voir EvenementGroupeAdapter.
 */
public record EvenementGroupe(
        String eventId,
        Long commandeId,
        String clientId,
        String numeroCommande,
        String codeSuivi,
        List<Produit> produits,
        // stock.bas (Catalogue) ; types objets car absents des autres événements
        Long produitId,
        String artisanId,
        Integer quantiteDisponible,
        // retrait.produit (Catalogue)
        String nom) {

    public record Produit(String produitId, String nom) {
    }
}
