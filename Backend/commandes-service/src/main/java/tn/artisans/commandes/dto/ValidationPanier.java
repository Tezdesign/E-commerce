package tn.artisans.commandes.dto;
import jakarta.validation.constraints.NotBlank;
public record ValidationPanier(@NotBlank String adresseLivraison, @NotBlank String methodePaiement) {}
