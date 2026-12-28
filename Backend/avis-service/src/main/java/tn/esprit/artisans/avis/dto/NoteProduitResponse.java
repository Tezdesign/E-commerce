package tn.esprit.artisans.avis.dto;

/** Une ligne de la liste des produits notés. */
public record NoteProduitResponse(Long produitId, String nom, String artisanId, Double moyenne, long nombreAvis) {
}
