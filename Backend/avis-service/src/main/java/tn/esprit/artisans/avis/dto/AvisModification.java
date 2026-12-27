package tn.esprit.artisans.avis.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Modification d'un avis : le produit ne change pas. */
public record AvisModification(
        @NotNull(message = "La note est obligatoire")
        @Min(value = 1, message = "La note va de 1 à 5")
        @Max(value = 5, message = "La note va de 1 à 5") Integer note,
        @Size(max = 120, message = "120 caractères au maximum") String titre,
        @NotBlank(message = "Le commentaire est obligatoire")
        @Size(max = 2000, message = "2000 caractères au maximum") String commentaire) {
}
