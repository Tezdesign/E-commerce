package tn.artisans.commandes.dto;
import jakarta.validation.constraints.NotBlank;
public record DemandePaiement(@NotBlank String methodePaiement) {}
