package tn.esprit.artisans.notification.dto;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * Les dates sont stockées à l'heure locale du serveur. L'API les renvoie avec leur décalage
 * (ex. 2026-12-19T23:15:00+01:00) pour que le front les affiche correctement,
 * même si le serveur (conteneur Docker) et le navigateur n'ont pas le même fuseau horaire.
 */
final class Dates {

    private Dates() {
    }

    static OffsetDateTime avecFuseau(LocalDateTime date) {
        return date == null ? null : date.atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }
}
