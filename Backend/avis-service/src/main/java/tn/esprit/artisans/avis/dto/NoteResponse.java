package tn.esprit.artisans.avis.dto;

import java.util.Map;

/** Note d'un produit. moyenne = null s'il n'a aucun avis ; repartition : nombre d'avis pour chaque note de 1 à 5. */
public record NoteResponse(Long produitId, String produitNom, Double moyenne, long nombreAvis,
                           Map<Integer, Long> repartition) {
}
