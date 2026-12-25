package tn.esprit.artisans.notification.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.artisans.notification.entity.Notification;
import tn.esprit.artisans.notification.entity.StatutNotification;
import tn.esprit.artisans.notification.entity.TypeNotification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** Idempotence : cet événement a-t-il déjà produit une notification pour ce destinataire ? */
    boolean existsByEvenementIdAndDestinataireId(String evenementId, String destinataireId);

    /** Retrouver le client d'une commande quand l'événement ne le donne pas. */
    Optional<Notification> findFirstByCommandeIdAndTypeOrderByIdDesc(Long commandeId, TypeNotification type);

    /** Notifications d'un utilisateur, avec filtre facultatif lue / non lue. */
    @Query("""
           SELECT n FROM Notification n
           WHERE n.destinataireId = :destinataireId
             AND n.statut = :statut
             AND (:lue IS NULL OR n.lue = :lue)
           """)
    Page<Notification> findMesNotifications(@Param("destinataireId") String destinataireId,
                                            @Param("statut") StatutNotification statut,
                                            @Param("lue") Boolean lue,
                                            Pageable pageable);

    Optional<Notification> findByIdAndDestinataireIdAndStatut(Long id, String destinataireId,
                                                              StatutNotification statut);

    long countByDestinataireIdAndStatutAndLueFalse(String destinataireId, StatutNotification statut);

    long countByStatut(StatutNotification statut);

    @Modifying
    @Query("""
           UPDATE Notification n SET n.lue = true, n.dateLecture = :date
           WHERE n.destinataireId = :destinataireId AND n.statut = :statut AND n.lue = false
           """)
    int marquerToutesLues(@Param("destinataireId") String destinataireId,
                          @Param("statut") StatutNotification statut,
                          @Param("date") LocalDateTime date);

    /** Recherche administrateur (filtres facultatifs). */
    @Query("""
           SELECT n FROM Notification n
           WHERE (:statut IS NULL OR n.statut = :statut)
             AND (:destinataireId IS NULL OR n.destinataireId = :destinataireId)
           """)
    Page<Notification> rechercher(@Param("statut") StatutNotification statut,
                                  @Param("destinataireId") String destinataireId,
                                  Pageable pageable);
}
