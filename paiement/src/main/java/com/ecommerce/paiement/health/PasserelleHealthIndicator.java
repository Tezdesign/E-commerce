package com.ecommerce.paiement.health;

import com.ecommerce.paiement.passerelle.Passerelle;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * HealthIndicator personnalise : ajoute le composant "passerelle" dans /actuator/health.
 * Le nom du composant vient du nom du bean sans le suffixe HealthIndicator.
 * Si la passerelle est DOWN, tout le service passe DOWN (HTTP 503) et,
 * avec eureka.client.healthcheck.enabled=true, Eureka affiche PAIEMENT en DOWN.
 */
@Component
public class PasserelleHealthIndicator implements HealthIndicator {

    private final Passerelle passerelle;

    public PasserelleHealthIndicator(Passerelle passerelle) {
        this.passerelle = passerelle;
    }

    @Override
    public Health health() {
        if (passerelle.estDisponible()) {
            return Health.up()
                    .withDetail("type", "simulee")
                    .withDetail("plafond", "5000 TND")
                    .build();
        }
        return Health.down()
                .withDetail("type", "simulee")
                .withDetail("raison", "La passerelle ne repond pas")
                .build();
    }
}
