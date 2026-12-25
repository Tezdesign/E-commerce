package tn.esprit.artisans.notification.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import tn.esprit.artisans.notification.entity.Notification;
import tn.esprit.artisans.notification.entity.StatutNotification;
import tn.esprit.artisans.notification.event.EvenementMetier;

public interface INotificationService {

    /** Transforme un événement métier reçu de RabbitMQ en notifications (une par destinataire). */
    List<Notification> traiterEvenement(EvenementMetier evenement);

    Page<Notification> mesNotifications(String destinataireId, Boolean lue, Pageable pageable);

    long compterNonLues(String destinataireId);

    Notification consulter(Long id, String utilisateurId, boolean admin);

    Notification marquerLue(Long id, String destinataireId);

    int marquerToutesLues(String destinataireId);

    /** L'utilisateur accepte-t-il les suggestions de produits ? (oui par défaut) */
    boolean suggestionsAcceptees(String utilisateurId);

    void choisirSuggestions(String utilisateurId, boolean acceptees);

    Page<Notification> rechercher(StatutNotification statut, String destinataireId, Pageable pageable);

    /** Regénère une notification en ECHEC (après correction ou activation du modèle). */
    Notification relancer(Long id);
}
