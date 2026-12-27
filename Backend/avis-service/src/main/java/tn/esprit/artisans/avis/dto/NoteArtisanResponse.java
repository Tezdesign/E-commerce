package tn.esprit.artisans.avis.dto;

/** Réputation d'un artisan : moyenne de tous les avis publiés sur ses produits. */
public record NoteArtisanResponse(String artisanId, Double moyenne, long nombreAvis) {
}
