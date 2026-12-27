package tn.esprit.artisans.avis.event;

import java.time.Instant;

/**
 * Événement I-11, publié sur l'exchange "avis.events" avec la clé "avis.publie"
 * à chaque fois que la note d'un produit change (avis publié, modifié, supprimé, masqué, republié).
 *
 * Le service intelligence lit produitId, moyenne, nombreAvis et occurredAt.
 * Les autres champs permettront à Notifications de prévenir l'artisan.
 *
 * @param nouvelAvis true seulement quand un client vient de publier un avis
 * @param moyenne    null si le produit n'a plus aucun avis
 */
public record AvisPublie(String eventId, Instant occurredAt, Long produitId, Double moyenne, long nombreAvis,
                         boolean nouvelAvis, Long avisId, Integer note, String artisanId) {
}
