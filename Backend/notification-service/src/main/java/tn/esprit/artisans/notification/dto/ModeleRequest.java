package tn.esprit.artisans.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.artisans.notification.entity.TypeNotification;

/** Corps des requêtes POST / PUT /api/modeles. */
public record ModeleRequest(
        @NotNull(message = "Le code est obligatoire")
        TypeNotification code,

        @NotBlank(message = "Le titre est obligatoire")
        @Size(max = 150)
        String titreModele,

        @NotBlank(message = "Le contenu est obligatoire")
        @Size(max = 1000)
        String contenuModele,

        Boolean actif) {
}
