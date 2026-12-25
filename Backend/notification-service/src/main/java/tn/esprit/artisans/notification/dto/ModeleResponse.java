package tn.esprit.artisans.notification.dto;

import java.time.OffsetDateTime;

import tn.esprit.artisans.notification.entity.ModeleMessage;
import tn.esprit.artisans.notification.entity.TypeNotification;

public record ModeleResponse(
        Long id,
        TypeNotification code,
        String titreModele,
        String contenuModele,
        boolean actif,
        OffsetDateTime dateModification) {

    public static ModeleResponse from(ModeleMessage m) {
        return new ModeleResponse(m.getId(), m.getCode(), m.getTitreModele(), m.getContenuModele(),
                m.isActif(), Dates.avecFuseau(m.getDateModification()));
    }
}
