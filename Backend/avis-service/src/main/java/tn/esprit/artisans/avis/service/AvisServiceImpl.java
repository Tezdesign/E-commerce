package tn.esprit.artisans.avis.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import tn.esprit.artisans.avis.client.AchatVerificateur;
import tn.esprit.artisans.avis.client.VerificationAchat;
import tn.esprit.artisans.avis.dto.AvisModification;
import tn.esprit.artisans.avis.dto.AvisRequest;
import tn.esprit.artisans.avis.dto.Lecteur;
import tn.esprit.artisans.avis.dto.SignalementRequest;
import tn.esprit.artisans.avis.entity.Avis;
import tn.esprit.artisans.avis.entity.Signalement;
import tn.esprit.artisans.avis.entity.StatutAvis;
import tn.esprit.artisans.avis.entity.StatutSignalement;
import tn.esprit.artisans.avis.exception.AccesInterditException;
import tn.esprit.artisans.avis.exception.ConflictException;
import tn.esprit.artisans.avis.exception.ResourceNotFoundException;
import tn.esprit.artisans.avis.repository.AvisRepository;
import tn.esprit.artisans.avis.repository.SignalementRepository;

/**
 * Règles métier des avis.
 *
 * Les écritures sont en READ_COMMITTED : après avoir obtenu le verrou sur la note du produit, le calcul
 * de la moyenne doit voir les avis que la transaction précédente vient de valider.
 */
@Service
public class AvisServiceImpl implements IAvisService {

    private static final Logger log = LoggerFactory.getLogger(AvisServiceImpl.class);

    private final AvisRepository avisRepository;
    private final SignalementRepository signalementRepository;
    private final AchatVerificateur achatVerificateur;
    private final INoteService noteService;
    private final IProduitService produitService;
    private final TransactionTemplate transaction;
    private final int seuilSignalements;

    public AvisServiceImpl(AvisRepository avisRepository, SignalementRepository signalementRepository,
                           AchatVerificateur achatVerificateur, INoteService noteService,
                           IProduitService produitService, PlatformTransactionManager transactionManager,
                           @Value("${app.moderation.seuil-signalements:3}") int seuilSignalements) {
        this.avisRepository = avisRepository;
        this.signalementRepository = signalementRepository;
        this.achatVerificateur = achatVerificateur;
        this.noteService = noteService;
        this.produitService = produitService;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.seuilSignalements = seuilSignalements;
    }

    // ------------------------------------------------------------------
    //  Client
    // ------------------------------------------------------------------

    /**
     * Pas de @Transactional ici : l'appel à Commandes peut durer plusieurs secondes, et il ne faut pas
     * garder une connexion à la base ouverte pendant ce temps. Seule l'écriture est une transaction.
     */
    @Override
    public Avis publier(AvisRequest demande, Lecteur client) {
        Long produitId = demande.produitId();
        if (avisRepository.existsByClientIdAndProduitId(client.id(), produitId)) {
            throw new ConflictException("Vous avez déjà donné votre avis sur ce produit : modifiez-le");
        }
        if (produitService.estRetire(produitId)) {
            throw new ConflictException("Ce produit n'est plus en vente");
        }
        VerificationAchat achat = achatVerificateur.verifier(client.id(), produitId);
        if (!achat.achatConfirme()) {
            throw new AccesInterditException("Seul un client qui a reçu ce produit peut donner son avis");
        }
        noteService.creerSiAbsente(produitId);
        return transaction.execute(statut -> {
            // saveAndFlush : la contrainte d'unicité est vérifiée ici, avant le calcul de la moyenne
            Avis avis = avisRepository.saveAndFlush(new Avis(produitId, client.id(), client.nom(), achat.commandeId(),
                    demande.note(), nettoyer(demande.titre()), demande.commentaire().strip()));
            noteService.recalculer(avis, true);
            log.info("Avis {} publié sur le produit {} (note {})", avis.getId(), produitId, avis.getNote());
            return avis;
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Avis> mesAvis(String clientId, int page, int size) {
        return avisRepository.findByClientId(clientId, PageRequest.of(page, size, TriAvis.RECENTS.sort()));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Avis modifier(Long id, AvisModification demande, Lecteur client) {
        Avis avis = pourModification(id, client);
        if (!avis.estDe(client.id())) {
            throw new AccesInterditException("Vous ne pouvez modifier que votre propre avis");
        }
        // Un avis masqué ou en modération peut être corrigé, mais seul l'administrateur le republie
        avis.modifier(demande.note(), nettoyer(demande.titre()), demande.commentaire().strip());
        avisRepository.flush();
        noteService.recalculer(avis, false);
        return avis;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void supprimer(Long id, Lecteur lecteur) {
        Avis avis = pourModification(id, lecteur);
        if (!lecteur.admin()) {
            if (!avis.estDe(lecteur.id())) {
                throw new AccesInterditException("Vous ne pouvez supprimer que votre propre avis");
            }
            // Sinon il suffirait de supprimer un avis masqué puis de le republier pour contourner la modération
            if (avis.getStatut() != StatutAvis.PUBLIE) {
                throw new AccesInterditException("Cet avis est traité par la modération : il ne peut pas être supprimé");
            }
        }
        signalementRepository.deleteByAvisId(id);
        avisRepository.delete(avis);
        avisRepository.flush();
        noteService.recalculer(avis, false);
        log.info("Avis {} supprimé par {}", id, lecteur.admin() ? "un administrateur" : "son auteur");
    }

    // ------------------------------------------------------------------
    //  Lecture publique
    // ------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public Page<Avis> lister(Long produitId, String artisanId, Integer note, TriAvis tri, int page, int size) {
        return avisRepository.rechercherPublies(produitId, artisanId, note, PageRequest.of(page, size, tri.sort()));
    }

    @Override
    @Transactional(readOnly = true)
    public Avis consulter(Long id, Lecteur lecteur) {
        return avisRepository.findById(id).filter(a -> estVisible(a, lecteur)).orElseThrow(() -> introuvable(id));
    }

    // ------------------------------------------------------------------
    //  Signalements et modération
    // ------------------------------------------------------------------

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Signalement signaler(Long id, SignalementRequest demande, Lecteur lecteur) {
        Avis avis = pourModification(id, lecteur);
        if (avis.estDe(lecteur.id())) {
            throw new AccesInterditException("Vous ne pouvez pas signaler votre propre avis");
        }
        if (signalementRepository.existsByAvisIdAndClientId(id, lecteur.id())) {
            throw new ConflictException("Vous avez déjà signalé cet avis");
        }
        Signalement signalement = signalementRepository.saveAndFlush(
                new Signalement(avis, lecteur.id(), demande.motif(), nettoyer(demande.precisions())));
        if (avis.getStatut() == StatutAvis.PUBLIE
                && signalementRepository.countByAvisIdAndStatut(id, StatutSignalement.OUVERT) >= seuilSignalements) {
            log.info("Avis {} : {} signalements, mis en modération", id, seuilSignalements);
            changerStatut(avis, StatutAvis.EN_MODERATION);
        }
        return signalement;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Avis> parStatut(StatutAvis statut, int page, int size) {
        return avisRepository.findByStatut(statut, PageRequest.of(page, size, TriAvis.RECENTS.sort()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Signalement> signalements(Long avisId) {
        if (!avisRepository.existsById(avisId)) {
            throw introuvable(avisId);
        }
        return signalementRepository.findByAvisIdOrderByDateDesc(avisId);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Avis moderer(Long id, StatutAvis decision) {
        if (decision == StatutAvis.EN_MODERATION) {
            throw new ConflictException("La décision est PUBLIE ou MASQUE");
        }
        Avis avis = avisRepository.findByIdPourModification(id).orElseThrow(() -> introuvable(id));
        // La décision traite d'un coup tous les signalements ouverts de l'avis
        StatutSignalement suite = decision == StatutAvis.MASQUE ? StatutSignalement.ACCEPTE : StatutSignalement.REJETE;
        signalementRepository.findByAvisIdAndStatut(id, StatutSignalement.OUVERT).forEach(s -> s.setStatut(suite));
        if (avis.getStatut() != decision) {
            changerStatut(avis, decision);
        }
        return avis;
    }

    // ------------------------------------------------------------------

    private void changerStatut(Avis avis, StatutAvis statut) {
        avis.setStatut(statut);
        avisRepository.flush();
        noteService.recalculer(avis, false);
    }

    /** Verrouille l'avis. 404 s'il n'existe pas, ou si l'utilisateur n'a pas le droit de savoir qu'il existe. */
    private Avis pourModification(Long id, Lecteur lecteur) {
        return avisRepository.findByIdPourModification(id)
                .filter(a -> estVisible(a, lecteur)).orElseThrow(() -> introuvable(id));
    }

    private boolean estVisible(Avis avis, Lecteur lecteur) {
        return lecteur.admin() || avis.estDe(lecteur.id())
                || (avis.getStatut() == StatutAvis.PUBLIE && !produitService.estRetire(avis.getProduitId()));
    }

    private static String nettoyer(String texte) {
        return texte == null || texte.isBlank() ? null : texte.strip();
    }

    private static ResourceNotFoundException introuvable(Long id) {
        return new ResourceNotFoundException("Avis introuvable : id=" + id);
    }
}
