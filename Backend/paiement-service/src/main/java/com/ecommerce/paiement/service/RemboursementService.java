package com.ecommerce.paiement.service;

import com.ecommerce.paiement.dto.RemboursementRequest;
import com.ecommerce.paiement.dto.RemboursementResponse;
import com.ecommerce.paiement.entity.Remboursement;
import com.ecommerce.paiement.entity.StatutTransaction;
import com.ecommerce.paiement.entity.Transaction;
import com.ecommerce.paiement.exception.ConflitMetierException;
import com.ecommerce.paiement.exception.RessourceIntrouvableException;
import com.ecommerce.paiement.producer.PaiementProducer;
import com.ecommerce.paiement.repository.RemboursementRepository;
import com.ecommerce.paiement.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;

@Service
public class RemboursementService {

    private final TransactionRepository transactionRepository;
    private final RemboursementRepository remboursementRepository;
    private final PaiementProducer paiementProducer;

    public RemboursementService(TransactionRepository transactionRepository,
                                RemboursementRepository remboursementRepository,
                                PaiementProducer paiementProducer) {
        this.transactionRepository = transactionRepository;
        this.remboursementRepository = remboursementRepository;
        this.paiementProducer = paiementProducer;
    }

    /**
     * Rembourse tout ou partie d'un paiement.
     * Regle : le cumul rembourse ne depasse jamais le montant paye.
     * Plus tard, l'evenement CommandeAnnulee appellera cette methode pour le reste du montant.
     */
    @Transactional
    public RemboursementResponse rembourser(Long transactionId, RemboursementRequest req) {
        Transaction t = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new RessourceIntrouvableException("Transaction " + transactionId + " introuvable"));

        if (t.getStatut() != StatutTransaction.REUSSIE
                && t.getStatut() != StatutTransaction.REMBOURSEE_PARTIELLEMENT) {
            throw new ConflitMetierException("Seul un paiement reussi peut etre rembourse (statut actuel : "
                    + t.getStatut() + ")");
        }

        BigDecimal dejaRembourse = remboursementRepository.totalRembourse(transactionId);
        BigDecimal restant = t.getMontant().subtract(dejaRembourse);
        if (req.montant().compareTo(restant) > 0) {
            throw new ConflitMetierException("Montant demande (" + req.montant()
                    + " TND) superieur au montant restant remboursable (" + restant + " TND)");
        }

        Remboursement r = new Remboursement();
        r.setTransaction(t);
        r.setMontant(req.montant());
        r.setMotif(req.motif());
        r = remboursementRepository.save(r);

        t.setStatut(req.montant().compareTo(restant) == 0
                ? StatutTransaction.REMBOURSEE
                : StatutTransaction.REMBOURSEE_PARTIELLEMENT);

        // Publication asynchrone (apres le commit) : PaiementRembourse
        paiementProducer.envoyerNotification("PaiementRembourse : commande " + t.getCommandeId()
                + ", client " + t.getClientId() + ", transaction " + t.getId()
                + ", montant rembourse " + r.getMontant() + " " + t.getDevise()
                + ", statut " + t.getStatut());
        return RemboursementResponse.de(r);
    }

    /**
     * Appele par le consommateur RabbitMQ de CommandeAnnulee.
     * Rembourse le reste a rembourser de la commande ; ne leve jamais d'exception metier
     * (un message en erreur serait rejete), renvoie un texte decrivant ce qui a ete fait.
     * Idempotent : un second message pour la meme commande ne rembourse rien.
     */
    @Transactional
    public String rembourserCommandeAnnulee(String commandeId) {
        Transaction t = transactionRepository.findFirstByCommandeIdAndStatutIn(commandeId,
                        EnumSet.of(StatutTransaction.REUSSIE, StatutTransaction.REMBOURSEE_PARTIELLEMENT))
                .orElse(null);
        if (t == null) {
            return "Aucun paiement a rembourser pour la commande " + commandeId
                    + " (commande non payee, paiement refuse ou deja rembourse)";
        }
        BigDecimal restant = t.getMontant().subtract(remboursementRepository.totalRembourse(t.getId()));
        if (restant.signum() <= 0) {
            return "Commande " + commandeId + " deja entierement remboursee";
        }
        RemboursementResponse r = rembourser(t.getId(), new RemboursementRequest(restant, "Commande annulee"));
        return "Remboursement automatique : " + r.montant() + " TND pour la commande " + commandeId
                + " (transaction " + t.getId() + ", remboursement " + r.id() + ")";
    }

    @Transactional(readOnly = true)
    public List<RemboursementResponse> lister(Long transactionId) {
        if (!transactionRepository.existsById(transactionId)) {
            throw new RessourceIntrouvableException("Transaction " + transactionId + " introuvable");
        }
        return remboursementRepository.findByTransactionIdOrderByDateAsc(transactionId).stream()
                .map(RemboursementResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public RemboursementResponse detail(Long transactionId, Long remboursementId) {
        return remboursementRepository.findByIdAndTransactionId(remboursementId, transactionId)
                .map(RemboursementResponse::de)
                .orElseThrow(() -> new RessourceIntrouvableException("Remboursement " + remboursementId
                        + " introuvable pour la transaction " + transactionId));
    }
}
