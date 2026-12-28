package com.example.demo.livraison.health;

import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Component;

import com.example.demo.livraison.Domain.StatutLivreur;
import com.example.demo.livraison.Domain.StatutTournee;
import com.example.demo.livraison.repository.LivreurRepository;
import com.example.demo.livraison.repository.TourneeRepository;

import lombok.RequiredArgsConstructor;

// Apparaît sous le nom "livraison" dans /actuator/health.
// Indicateur informatif : il reste UP tant que la base répond ; l'absence de
// livreur disponible est une situation métier, pas une panne technique.
@Component
@RequiredArgsConstructor
public class LivraisonHealthIndicator extends AbstractHealthIndicator {

    private final LivreurRepository livreurRepository;
    private final TourneeRepository tourneeRepository;

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        long disponibles = livreurRepository.countByStatut(StatutLivreur.DISPONIBLE);
        long tourneesEnCours = tourneeRepository.countByStatut(StatutTournee.EN_COURS);
        // Si la base est injoignable, l'exception est interceptée par
        // AbstractHealthIndicator et le composant passe DOWN.
        builder.up()
               .withDetail("livreursDisponibles", disponibles)
               .withDetail("tourneesEnCours", tourneesEnCours);
    }
}
