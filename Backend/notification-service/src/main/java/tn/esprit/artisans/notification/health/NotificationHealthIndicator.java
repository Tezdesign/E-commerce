package tn.esprit.artisans.notification.health;

import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Component;

import tn.esprit.artisans.notification.entity.StatutNotification;
import tn.esprit.artisans.notification.repository.ModeleMessageRepository;
import tn.esprit.artisans.notification.repository.NotificationRepository;

/**
 * Chapitre 4 : apparaît sous "notifications" dans /actuator/health (et donc dans Eureka).
 * Reste UP tant que la base répond ; des notifications en échec sont une information
 * métier, pas une panne technique.
 */
@Component("notifications")
public class NotificationHealthIndicator extends AbstractHealthIndicator {

    private final NotificationRepository notificationRepository;
    private final ModeleMessageRepository modeleRepository;

    public NotificationHealthIndicator(NotificationRepository notificationRepository,
                                       ModeleMessageRepository modeleRepository) {
        this.notificationRepository = notificationRepository;
        this.modeleRepository = modeleRepository;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        builder.up()
               .withDetail("notificationsEnEchec", notificationRepository.countByStatut(StatutNotification.ECHEC))
               .withDetail("modelesActifs", modeleRepository.countByActifTrue());
    }
}
