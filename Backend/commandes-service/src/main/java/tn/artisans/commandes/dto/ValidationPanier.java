package tn.artisans.commandes.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
// Destinataire facultatif tant que le panier ne le demande pas ; mêmes formats que dans Livraison
public record ValidationPanier(@NotBlank String adresseLivraison, @NotBlank String methodePaiement,
                               @Size(max = 150) String destinataireNom,
                               @Pattern(regexp = "^[0-9+ ]{8,20}$") String destinataireTelephone) {}
