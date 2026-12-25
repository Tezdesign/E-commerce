package tn.esprit.artisans.notification.dto;

import java.time.OffsetDateTime;

import tn.esprit.artisans.notification.entity.Notification;
import tn.esprit.artisans.notification.entity.StatutNotification;
import tn.esprit.artisans.notification.entity.TypeNotification;

/** Ce que l'API renvoie : on n'expose jamais directement l'entité JPA. */
public record NotificationResponse(
        Long id,
        String destinataireId,
        Long commandeId,
        TypeNotification type,
        String titre,
        String contenu,
        StatutNotification statut,
        String motifEchec,
        boolean lue,
        OffsetDateTime dateCreation,
        OffsetDateTime dateLecture) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getDestinataireId(), n.getCommandeId(), n.getType(),
                n.getTitre(), n.getContenu(), n.getStatut(), n.getMotifEchec(), n.isLue(),
                Dates.avecFuseau(n.getDateCreation()), Dates.avecFuseau(n.getDateLecture()));
    }
}
