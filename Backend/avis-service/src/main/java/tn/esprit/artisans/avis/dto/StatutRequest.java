package tn.esprit.artisans.avis.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.artisans.avis.entity.StatutAvis;

/** Décision de modération : PUBLIE ou MASQUE. */
public record StatutRequest(@NotNull(message = "Le statut est obligatoire") StatutAvis statut) {
}
