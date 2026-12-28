package tn.esprit.artisans.avis.event;

import java.time.Instant;

/**
 * Événement du Catalogue (I-7) : produit.cree, produit.modifie ou produit.supprime.
 * Seuls les champs utiles à Avis sont lus, les autres (prix, images...) sont ignorés.
 */
public record ProduitEvenement(String eventId, Instant occurredAt, Long produitId, String nom, String artisanId,
                               String statut) {
}
