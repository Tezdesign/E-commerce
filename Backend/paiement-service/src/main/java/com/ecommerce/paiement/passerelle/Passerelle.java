package com.ecommerce.paiement.passerelle;

import com.ecommerce.paiement.entity.MethodePaiement;

import java.math.BigDecimal;

/**
 * Abstraction de la passerelle de paiement.
 * Le service depend de cette interface, pas d'une classe concrete :
 * on peut remplacer la simulation par une vraie passerelle sans toucher au service.
 */
public interface Passerelle {

    ReponsePasserelle debiter(BigDecimal montant, MethodePaiement methode);

    /** Utilise par PasserelleHealthIndicator pour /actuator/health. */
    boolean estDisponible();
}
