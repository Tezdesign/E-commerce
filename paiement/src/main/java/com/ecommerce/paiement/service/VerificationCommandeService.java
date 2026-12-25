package com.ecommerce.paiement.service;

import com.ecommerce.paiement.client.CommandeClient;
import com.ecommerce.paiement.client.CommandeDto;
import com.ecommerce.paiement.dto.PaiementRequest;
import com.ecommerce.paiement.exception.AccesRefuseException;
import com.ecommerce.paiement.exception.ConflitMetierException;
import com.ecommerce.paiement.exception.RessourceIntrouvableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Regles metier verifiees aupres du service Commandes (appel OpenFeign) avant d'encaisser :
 * 1. la commande existe                         -> sinon 404
 * 2. elle appartient au client qui paie         -> sinon 403
 * 3. elle est EN_ATTENTE_PAIEMENT               -> sinon 409
 * 4. le montant paye est egal au total          -> sinon 409
 */
@Service
public class VerificationCommandeService {

    private final CommandeClient commandeClient;
    private final boolean active;
    private final String statutPayable;

    public VerificationCommandeService(CommandeClient commandeClient,
                                       @Value("${paiement.commandes.verification-active:true}") boolean active,
                                       @Value("${paiement.commandes.statut-payable:EN_ATTENTE_PAIEMENT}") String statutPayable) {
        this.commandeClient = commandeClient;
        this.active = active;
        this.statutPayable = statutPayable;
    }

    public void verifier(PaiementRequest req) {
        if (!active) {
            return;
        }
        // Regle 1 : 404 leve par CommandesErrorDecoder si Commandes repond 404
        CommandeDto commande = commandeClient.findById(req.commandeId());
        if (commande == null) {
            throw new RessourceIntrouvableException("Commande " + req.commandeId() + " introuvable");
        }
        // Regle 2
        if (commande.clientId() == null || !commande.clientId().equals(req.clientId())) {
            throw new AccesRefuseException("La commande " + req.commandeId()
                    + " n'appartient pas au client " + req.clientId());
        }
        // Regle 3
        if (!statutPayable.equals(commande.statut())) {
            throw new ConflitMetierException("La commande " + req.commandeId()
                    + " n'est pas en attente de paiement (statut : " + commande.statut() + ")");
        }
        // Regle 4
        if (commande.montantTotal() == null || commande.montantTotal().compareTo(req.montant()) != 0) {
            throw new ConflitMetierException("Montant paye (" + req.montant()
                    + " TND) different du total de la commande " + req.commandeId()
                    + " (" + commande.montantTotal() + " TND)");
        }
    }
}
