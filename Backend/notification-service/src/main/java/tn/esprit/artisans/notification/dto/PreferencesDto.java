package tn.esprit.artisans.notification.dto;

import jakarta.validation.constraints.NotNull;

/** Préférences de l'utilisateur connecté. */
public record PreferencesDto(
        @NotNull(message = "suggestions est obligatoire (true ou false)") Boolean suggestions) {
}
