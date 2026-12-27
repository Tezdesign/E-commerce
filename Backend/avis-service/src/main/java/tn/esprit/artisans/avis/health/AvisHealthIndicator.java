package tn.esprit.artisans.avis.health;

import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Component;

import tn.esprit.artisans.avis.entity.StatutAvis;
import tn.esprit.artisans.avis.repository.AvisRepository;
import tn.esprit.artisans.avis.repository.EvenementSortantRepository;

/**
 * Chapitre 4 : apparaît sous "avis" dans /actuator/health (et donc dans Eureka).
 * Des avis à modérer ou des événements en attente sont une information, pas une panne : le statut reste UP.
 */
@Component("avis")
public class AvisHealthIndicator extends AbstractHealthIndicator {

    private final AvisRepository avisRepository;
    private final EvenementSortantRepository evenementRepository;

    public AvisHealthIndicator(AvisRepository avisRepository, EvenementSortantRepository evenementRepository) {
        this.avisRepository = avisRepository;
        this.evenementRepository = evenementRepository;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        builder.up()
               .withDetail("avisPublies", avisRepository.countByStatut(StatutAvis.PUBLIE))
               .withDetail("avisEnModeration", avisRepository.countByStatut(StatutAvis.EN_MODERATION))
               .withDetail("evenementsEnAttente", evenementRepository.countByPublieLeIsNull());
    }
}
