package com.ecommerce.paiement.passerelle;

import com.ecommerce.paiement.entity.MethodePaiement;
import com.ecommerce.paiement.exception.PasserelleIndisponibleException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Passerelle simulee : aucune donnee bancaire n'est traitee.
 * Regles deterministes, pour pouvoir reproduire chaque cas en test :
 * - montant superieur a 5000 TND : refuse (plafond depasse) ;
 * - VIREMENT : reste EN_ATTENTE, confirme plus tard par POST /paiements/webhook ;
 * - sinon : accepte.
 * Une panne peut etre simulee (atelier Actuator) : voir SimulationController.
 */
@Component
public class PasserelleSimulee implements Passerelle {

    static final BigDecimal PLAFOND = new BigDecimal("5000");

    private final AtomicBoolean disponible = new AtomicBoolean(true);

    @Override
    public ReponsePasserelle debiter(BigDecimal montant, MethodePaiement methode) {
        if (!disponible.get()) {
            throw new PasserelleIndisponibleException(
                    "La passerelle de paiement ne repond pas. La commande reste en attente de paiement ; reessayez plus tard.");
        }
        String reference = "SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (montant.compareTo(PLAFOND) > 0) {
            return new ReponsePasserelle(ResultatPasserelle.REFUSE, reference, "Plafond de 5000 TND depasse");
        }
        if (methode == MethodePaiement.VIREMENT) {
            return new ReponsePasserelle(ResultatPasserelle.EN_ATTENTE, reference, "Virement en cours de confirmation");
        }
        return new ReponsePasserelle(ResultatPasserelle.ACCEPTE, reference, null);
    }

    @Override
    public boolean estDisponible() {
        return disponible.get();
    }

    public void definirDisponibilite(boolean valeur) {
        disponible.set(valeur);
    }
}
