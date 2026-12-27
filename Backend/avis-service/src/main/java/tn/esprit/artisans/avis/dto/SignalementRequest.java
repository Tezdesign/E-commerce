package tn.esprit.artisans.avis.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.artisans.avis.entity.MotifSignalement;

public record SignalementRequest(
        @NotNull(message = "Le motif est obligatoire") MotifSignalement motif,
        @Size(max = 500, message = "500 caractères au maximum") String precisions) {
}
