package tn.esprit.artisans.notification.entity;

/**
 * Types d'événements métier qui produisent une notification.
 * Chaque type correspond à un ModeleMessage (même code).
 */
public enum TypeNotification {
    // Publiés par Commandes
    COMMANDE_PAYEE,
    COMMANDE_A_PREPARER,
    COMMANDE_ANNULEE,
    // Publiés par Livraison
    LIVRAISON_AFFECTEE,
    LIVRAISON_COLLECTEE,
    LIVRAISON_EN_COURS,
    LIVRAISON_LIVREE,
    LIVRAISON_ECHEC,
    LIVRAISON_ANNULEE,
    // Publiés par Livraison, destinés au livreur
    LIVREUR_COLIS_AFFECTE,
    LIVREUR_COLIS_ANNULE,
    // Publié par le service intelligence (commun-service)
    SUGGESTION_PRETE,
    // Publié par le Catalogue (I-9), destiné à l'artisan
    STOCK_BAS,
    // Publié par le Catalogue quand l'admin retire un produit, destiné à l'artisan
    PRODUIT_RETIRE
}
