package tn.esprit.artisans.avis.dto;

import java.time.OffsetDateTime;

import tn.esprit.artisans.avis.entity.MotifSignalement;
import tn.esprit.artisans.avis.entity.Signalement;
import tn.esprit.artisans.avis.entity.StatutSignalement;

public record SignalementResponse(Long id, Long avisId, MotifSignalement motif, String precisions,
                                  StatutSignalement statut, OffsetDateTime date) {

    public static SignalementResponse from(Signalement s) {
        return new SignalementResponse(s.getId(), s.getAvis().getId(), s.getMotif(), s.getPrecisions(),
                s.getStatut(), Dates.avecFuseau(s.getDate()));
    }
}
