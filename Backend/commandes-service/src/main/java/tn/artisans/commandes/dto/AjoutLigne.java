package tn.artisans.commandes.dto;
import jakarta.validation.constraints.*;
public record AjoutLigne(@NotNull Long produitId, @Min(1) int quantite) {}
