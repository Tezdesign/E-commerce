package com.ecommerce.paiement.service;

import com.ecommerce.paiement.dto.PageResponse;
import com.ecommerce.paiement.dto.PaiementRequest;
import com.ecommerce.paiement.dto.TransactionResponse;
import com.ecommerce.paiement.dto.WebhookRequest;
import com.ecommerce.paiement.entity.StatutTransaction;
import com.ecommerce.paiement.entity.Transaction;
import com.ecommerce.paiement.exception.ConflitMetierException;
import com.ecommerce.paiement.exception.RequeteInvalideException;
import com.ecommerce.paiement.exception.RessourceIntrouvableException;
import com.ecommerce.paiement.passerelle.Passerelle;
import com.ecommerce.paiement.passerelle.ReponsePasserelle;
import com.ecommerce.paiement.passerelle.ResultatPasserelle;
import com.ecommerce.paiement.event.PaiementConfirmeEvent;
import com.ecommerce.paiement.producer.PaiementProducer;
import com.ecommerce.paiement.repository.TransactionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.Optional;

/**
 * Logique metier du paiement : encaisser, confirmer (webhook), consulter.
 * Aucune gestion de stock ni d'e-mail ici : ce sont les responsabilites
 * des services Catalogue et Notifications.
 */
@Service
public class PaiementService {

    /** Une commande dans un de ces statuts ne peut pas etre payee une seconde fois. */
    private static final EnumSet<StatutTransaction> STATUTS_BLOQUANTS = EnumSet.of(
            StatutTransaction.EN_ATTENTE, StatutTransaction.REUSSIE, StatutTransaction.REMBOURSEE_PARTIELLEMENT);

    private final TransactionRepository transactionRepository;
    private final Passerelle passerelle;
    private final FactureService factureService;
    private final PaiementProducer paiementProducer;
    private final VerificationCommandeService verificationCommande;

    public PaiementService(TransactionRepository transactionRepository, Passerelle passerelle,
                           FactureService factureService, PaiementProducer paiementProducer,
                           VerificationCommandeService verificationCommande) {
        this.transactionRepository = transactionRepository;
        this.passerelle = passerelle;
        this.factureService = factureService;
        this.paiementProducer = paiementProducer;
        this.verificationCommande = verificationCommande;
    }

    /** POST /paiements : une seule transaction ACID. */
    @Transactional
    public ResultatEncaissement encaisser(PaiementRequest req, String cleIdempotence) {
        if (cleIdempotence == null || cleIdempotence.isBlank()) {
            throw new RequeteInvalideException("L'en-tete 'Idempotency-Key' ne doit pas etre vide");
        }
        if (cleIdempotence.length() > 100) {
            throw new RequeteInvalideException("L'en-tete 'Idempotency-Key' ne doit pas depasser 100 caracteres");
        }

        // 1. Idempotence : la meme cle renvoie la meme transaction, sans nouveau debit
        Optional<Transaction> existante = transactionRepository.findByCleIdempotence(cleIdempotence);
        if (existante.isPresent()) {
            Transaction t = existante.get();
            if (!memeContenu(t, req)) {
                throw new ConflitMetierException("La cle d'idempotence '" + cleIdempotence
                        + "' a deja ete utilisee pour une autre requete (transaction " + t.getId() + ")");
            }
            return new ResultatEncaissement(TransactionResponse.de(t), false);
        }

        // 2. Verifier la commande aupres du service Commandes (OpenFeign) : 404, 403, 409, 502, 503
        verificationCommande.verifier(req);

        // 3. Une commande ne se paie qu'une fois
        if (transactionRepository.existsByCommandeIdAndStatutIn(req.commandeId(), STATUTS_BLOQUANTS)) {
            throw new ConflitMetierException("La commande " + req.commandeId()
                    + " est deja payee ou a un paiement en cours");
        }

        // 4. Enregistrer d'abord la transaction EN_ATTENTE
        Transaction t = new Transaction();
        t.setCommandeId(req.commandeId());
        t.setClientId(req.clientId());
        t.setMontant(req.montant());
        t.setMethode(req.methode());
        t.setCleIdempotence(cleIdempotence);
        t.setStatut(StatutTransaction.EN_ATTENTE);
        t = transactionRepository.saveAndFlush(t);

        // 5. Appeler la passerelle (interface : remplacable par une vraie passerelle)
        ReponsePasserelle reponse = passerelle.debiter(t.getMontant(), t.getMethode());
        t.setReferenceExterne(reponse.referenceExterne());
        appliquer(t, reponse.resultat());

        // 6. Publication asynchrone (apres le commit) : PaiementConfirme ou PaiementRefuse
        notifier(t);
        return new ResultatEncaissement(TransactionResponse.de(t), true);
    }

    /** POST /paiements/webhook : confirmation differee de la passerelle (ex. virement). */
    @Transactional
    public TransactionResponse traiterWebhook(WebhookRequest req) {
        if (req.resultat() == ResultatPasserelle.EN_ATTENTE) {
            throw new RequeteInvalideException("Le webhook doit porter un resultat definitif : ACCEPTE ou REFUSE");
        }
        Transaction t = transactionRepository.findByReferenceExterne(req.referenceExterne())
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Aucune transaction pour la reference " + req.referenceExterne()));
        // Webhook recu deux fois : sans effet, on renvoie l'etat actuel
        if (t.getStatut() == StatutTransaction.EN_ATTENTE) {
            appliquer(t, req.resultat());
            notifier(t);
        }
        return TransactionResponse.de(t);
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> lister(String commandeId, String clientId,
                                                    StatutTransaction statut, int page, int size) {
        if (page < 0) {
            throw new RequeteInvalideException("page doit etre superieur ou egal a 0");
        }
        if (size < 1 || size > 100) {
            throw new RequeteInvalideException("size doit etre compris entre 1 et 100");
        }
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "dateCreation"));
        return PageResponse.de(
                transactionRepository.rechercher(vide(commandeId), vide(clientId), statut, pageable),
                TransactionResponse::de);
    }

    @Transactional(readOnly = true)
    public TransactionResponse detail(Long id) {
        return TransactionResponse.de(transactionRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Transaction " + id + " introuvable")));
    }

    private void appliquer(Transaction t, ResultatPasserelle resultat) {
        switch (resultat) {
            case ACCEPTE -> {
                t.setStatut(StatutTransaction.REUSSIE);
                factureService.emettre(t);
            }
            case REFUSE -> t.setStatut(StatutTransaction.REFUSEE);
            case EN_ATTENTE -> t.setStatut(StatutTransaction.EN_ATTENTE);
        }
    }

    /**
     * Apres le commit :
     * - message texte dans paiementQueue (Notifications), comme avant ;
     * - PaiementConfirme en JSON sur paiements.events (service intelligence), si REUSSIE.
     * Rien pour un paiement encore EN_ATTENTE.
     */
    private void notifier(Transaction t) {
        String evenement = switch (t.getStatut()) {
            case REUSSIE -> "PaiementConfirme";
            case REFUSEE -> "PaiementRefuse";
            default -> null;
        };
        if (evenement != null) {
            paiementProducer.envoyerNotification(evenement + " : commande " + t.getCommandeId()
                    + ", client " + t.getClientId() + ", transaction " + t.getId()
                    + ", montant " + t.getMontant() + " " + t.getDevise());
        }
        // Service intelligence (I-6) : evenement JSON, uniquement pour un paiement reellement encaisse
        if (t.getStatut() == StatutTransaction.REUSSIE) {
            paiementProducer.publierPaiementConfirme(PaiementConfirmeEvent.de(t));
        }
    }

    private static boolean memeContenu(Transaction t, PaiementRequest req) {
        return t.getCommandeId().equals(req.commandeId())
                && t.getClientId().equals(req.clientId())
                && t.getMontant().compareTo(req.montant()) == 0
                && t.getMethode() == req.methode();
    }

    private static String vide(String valeur) {
        return (valeur == null || valeur.isBlank()) ? null : valeur;
    }
}
