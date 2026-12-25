package tn.esprit.artisans.notification.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.artisans.notification.entity.ModeleMessage;
import tn.esprit.artisans.notification.entity.Notification;
import tn.esprit.artisans.notification.entity.PreferenceNotification;
import tn.esprit.artisans.notification.entity.StatutNotification;
import tn.esprit.artisans.notification.entity.TypeNotification;
import tn.esprit.artisans.notification.event.EvenementMetier;
import tn.esprit.artisans.notification.exception.ConflictException;
import tn.esprit.artisans.notification.exception.EvenementInvalideException;
import tn.esprit.artisans.notification.exception.ResourceNotFoundException;
import tn.esprit.artisans.notification.repository.ModeleMessageRepository;
import tn.esprit.artisans.notification.repository.NotificationRepository;
import tn.esprit.artisans.notification.repository.PreferenceNotificationRepository;

@Service
@Transactional
public class NotificationServiceImpl implements INotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final NotificationRepository notificationRepository;
    private final ModeleMessageRepository modeleRepository;
    private final TemplateRenderer renderer;
    private final PreferenceNotificationRepository preferenceRepository;

    public NotificationServiceImpl(NotificationRepository notificationRepository,
                                   ModeleMessageRepository modeleRepository,
                                   TemplateRenderer renderer,
                                   PreferenceNotificationRepository preferenceRepository) {
        this.notificationRepository = notificationRepository;
        this.modeleRepository = modeleRepository;
        this.renderer = renderer;
        this.preferenceRepository = preferenceRepository;
    }

    // ------------------------------------------------------------------
    //  Réception des événements (appelé par le consommateur RabbitMQ)
    // ------------------------------------------------------------------

    @Override
    public List<Notification> traiterEvenement(EvenementMetier evenement) {
        verifier(evenement);

        ModeleMessage modele = modeleRepository.findByCode(evenement.type()).orElse(null);
        Map<String, String> variables = new HashMap<>();
        if (evenement.donnees() != null) {
            variables.putAll(evenement.donnees());
        }
        if (evenement.commandeId() != null) {
            variables.putIfAbsent("commandeId", evenement.commandeId().toString());
        }

        List<Notification> creees = new ArrayList<>();
        for (String destinataireId : new LinkedHashSet<>(evenement.destinataireIds())) {
            if (destinataireId == null || destinataireId.isBlank()) {
                log.warn("Destinataire vide ignoré dans l'événement {}", evenement.evenementId());
                continue;
            }
            // Idempotence : un événement reçu plusieurs fois ne crée pas de doublon
            if (notificationRepository.existsByEvenementIdAndDestinataireId(evenement.evenementId(), destinataireId)) {
                log.info("Événement {} déjà traité pour {} : ignoré", evenement.evenementId(), destinataireId);
                continue;
            }
            if (evenement.type() == TypeNotification.SUGGESTION_PRETE && !suggestionsAcceptees(destinataireId)) {
                log.info("Suggestion {} ignorée : refusée par {}", evenement.evenementId(), destinataireId);
                continue;
            }
            Notification n = new Notification();
            n.setDestinataireId(destinataireId);
            n.setEvenementId(evenement.evenementId());
            n.setCommandeId(evenement.commandeId());
            n.setType(evenement.type());
            n.setVariables(new HashMap<>(variables));
            genererMessage(n, modele);
            creees.add(notificationRepository.save(n));
        }
        log.info("Événement {} ({}) : {} notification(s) créée(s)",
                evenement.evenementId(), evenement.type(), creees.size());
        return creees;
    }

    private void verifier(EvenementMetier e) {
        if (e == null) {
            throw new EvenementInvalideException("Événement vide");
        }
        if (e.evenementId() == null || e.evenementId().isBlank()) {
            throw new EvenementInvalideException("evenementId manquant");
        }
        if (e.type() == null) {
            throw new EvenementInvalideException("type manquant pour l'événement " + e.evenementId());
        }
        if (e.destinataireIds() == null || e.destinataireIds().isEmpty()) {
            throw new EvenementInvalideException("Aucun destinataire pour l'événement " + e.evenementId());
        }
    }

    /** EN_ATTENTE -> DISPONIBLE si le message a pu être généré, sinon ECHEC avec un motif. */
    private void genererMessage(Notification n, ModeleMessage modele) {
        n.setModele(modele);
        if (modele == null || !modele.isActif()) {
            echec(n, "Aucun modèle actif pour le type " + n.getType());
            return;
        }
        TemplateRenderer.Rendu titre = renderer.rendre(modele.getTitreModele(), n.getVariables());
        TemplateRenderer.Rendu contenu = renderer.rendre(modele.getContenuModele(), n.getVariables());

        Set<String> manquantes = new LinkedHashSet<>(titre.variablesManquantes());
        manquantes.addAll(contenu.variablesManquantes());
        if (!manquantes.isEmpty()) {
            echec(n, "Variables manquantes dans l'événement : " + manquantes);
            return;
        }
        n.setTitre(titre.texte());
        n.setContenu(contenu.texte());
        n.setMotifEchec(null);
        n.setStatut(StatutNotification.DISPONIBLE);
    }

    private void echec(Notification n, String motif) {
        log.warn("Notification en échec (événement {}) : {}", n.getEvenementId(), motif);
        n.setTitre(n.getType().name());
        n.setContenu("Message non généré");
        n.setMotifEchec(motif);
        n.setStatut(StatutNotification.ECHEC);
    }

    // ------------------------------------------------------------------
    //  Consultation par l'utilisateur connecté
    // ------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public Page<Notification> mesNotifications(String destinataireId, Boolean lue, Pageable pageable) {
        return notificationRepository.findMesNotifications(destinataireId, StatutNotification.DISPONIBLE, lue, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public long compterNonLues(String destinataireId) {
        return notificationRepository.countByDestinataireIdAndStatutAndLueFalse(destinataireId,
                StatutNotification.DISPONIBLE);
    }

    @Override
    @Transactional(readOnly = true)
    public Notification consulter(Long id, String utilisateurId, boolean admin) {
        if (admin) {
            return notificationRepository.findById(id).orElseThrow(() -> introuvable(id));
        }
        return maNotification(id, utilisateurId);
    }

    @Override
    public Notification marquerLue(Long id, String destinataireId) {
        Notification n = maNotification(id, destinataireId);
        n.marquerLue();
        return n;
    }

    @Override
    public int marquerToutesLues(String destinataireId) {
        return notificationRepository.marquerToutesLues(destinataireId, StatutNotification.DISPONIBLE,
                LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean suggestionsAcceptees(String utilisateurId) {
        return !preferenceRepository.existsByUtilisateurIdAndSuggestionsFalse(utilisateurId);
    }

    @Override
    public void choisirSuggestions(String utilisateurId, boolean acceptees) {
        preferenceRepository.save(new PreferenceNotification(utilisateurId, acceptees));
    }

    /**
     * Un utilisateur n'accède qu'à SES notifications disponibles.
     * Sinon 404 (et non 403) pour ne pas révéler qu'une notification existe.
     */
    private Notification maNotification(Long id, String destinataireId) {
        return notificationRepository
                .findByIdAndDestinataireIdAndStatut(id, destinataireId, StatutNotification.DISPONIBLE)
                .orElseThrow(() -> introuvable(id));
    }

    // ------------------------------------------------------------------
    //  Administration
    // ------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public Page<Notification> rechercher(StatutNotification statut, String destinataireId, Pageable pageable) {
        return notificationRepository.rechercher(statut, destinataireId, pageable);
    }

    @Override
    public Notification relancer(Long id) {
        Notification n = notificationRepository.findById(id).orElseThrow(() -> introuvable(id));
        if (n.getStatut() != StatutNotification.ECHEC) {
            throw new ConflictException("Seule une notification en ECHEC peut être relancée (statut actuel : "
                    + n.getStatut() + ")");
        }
        genererMessage(n, modeleRepository.findByCode(n.getType()).orElse(null));
        return n;
    }

    private ResourceNotFoundException introuvable(Long id) {
        return new ResourceNotFoundException("Notification introuvable : id=" + id);
    }
}
