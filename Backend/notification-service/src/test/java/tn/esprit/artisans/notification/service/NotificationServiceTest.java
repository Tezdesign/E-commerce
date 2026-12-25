package tn.esprit.artisans.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.artisans.notification.entity.ModeleMessage;
import tn.esprit.artisans.notification.entity.Notification;
import tn.esprit.artisans.notification.entity.StatutNotification;
import tn.esprit.artisans.notification.entity.TypeNotification;
import tn.esprit.artisans.notification.event.EvenementMetier;
import tn.esprit.artisans.notification.exception.EvenementInvalideException;
import tn.esprit.artisans.notification.repository.ModeleMessageRepository;
import tn.esprit.artisans.notification.repository.NotificationRepository;

@SpringBootTest
@Transactional
class NotificationServiceTest {

    @Autowired
    private INotificationService service;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ModeleMessageRepository modeleRepository;

    private static EvenementMetier commandePayee(String evenementId, List<String> destinataires,
                                                 Map<String, String> donnees) {
        return new EvenementMetier(evenementId, TypeNotification.COMMANDE_PAYEE, destinataires, 154L, donnees, null);
    }

    @Test
    void commandePayeeCreeUneNotificationDisponible() {
        List<Notification> creees = service.traiterEvenement(
                commandePayee(UUID.randomUUID().toString(), List.of("client-1"), Map.of("numeroCommande", "CMD-154")));

        assertThat(creees).hasSize(1);
        Notification n = creees.get(0);
        assertThat(n.getStatut()).isEqualTo(StatutNotification.DISPONIBLE);
        assertThat(n.getTitre()).isEqualTo("Paiement confirmé");
        assertThat(n.getContenu()).isEqualTo("Votre commande CMD-154 est payée. Merci pour votre achat !");
        assertThat(n.isLue()).isFalse();
        assertThat(n.getCommandeId()).isEqualTo(154L);
    }

    @Test
    void evenementRecuDeuxFoisNeCreePasDeDoublon() {
        EvenementMetier evt = commandePayee("evt-doublon", List.of("client-1"), Map.of("numeroCommande", "CMD-1"));

        service.traiterEvenement(evt);
        List<Notification> deuxiemeFois = service.traiterEvenement(evt);

        assertThat(deuxiemeFois).isEmpty();
        assertThat(notificationRepository.existsByEvenementIdAndDestinataireId("evt-doublon", "client-1")).isTrue();
        assertThat(notificationRepository.findAll().stream()
                .filter(n -> n.getEvenementId().equals("evt-doublon")).count()).isEqualTo(1);
    }

    @Test
    void unEvenementPeutNotifierPlusieursDestinataires() {
        List<Notification> creees = service.traiterEvenement(
                commandePayee("evt-multi", List.of("client-1", "client-2", "client-1"), Map.of("numeroCommande", "CMD-9")));

        assertThat(creees).extracting(Notification::getDestinataireId).containsExactly("client-1", "client-2");
    }

    @Test
    void commandeIdEstUtilisableCommeVariable() {
        EvenementMetier evt = new EvenementMetier("evt-livraison", TypeNotification.LIVRAISON_AFFECTEE,
                List.of("client-1"), 77L, Map.of("codeSuivi", "LIV-AB12"), null);

        Notification n = service.traiterEvenement(evt).get(0);

        assertThat(n.getContenu()).contains("n°77").contains("LIV-AB12");
    }

    @Test
    void variableManquantePasseEnEchec() {
        Notification n = service.traiterEvenement(
                commandePayee("evt-incomplet", List.of("client-1"), Map.of())).get(0);

        assertThat(n.getStatut()).isEqualTo(StatutNotification.ECHEC);
        assertThat(n.getMotifEchec()).contains("numeroCommande");
    }

    @Test
    void modeleInactifPuisRelanceApresActivation() {
        ModeleMessage modele = modeleRepository.findByCode(TypeNotification.COMMANDE_ANNULEE).orElseThrow();
        modele.setActif(false);

        Notification n = service.traiterEvenement(new EvenementMetier("evt-annulee", TypeNotification.COMMANDE_ANNULEE,
                List.of("client-1"), 5L, Map.of("numeroCommande", "CMD-5"), null)).get(0);
        assertThat(n.getStatut()).isEqualTo(StatutNotification.ECHEC);

        modele.setActif(true);
        Notification relancee = service.relancer(n.getId());

        assertThat(relancee.getStatut()).isEqualTo(StatutNotification.DISPONIBLE);
        assertThat(relancee.getContenu()).isEqualTo("Votre commande CMD-5 a été annulée.");
    }

    @Test
    void evenementSansDestinataireEstRejete() {
        assertThatThrownBy(() -> service.traiterEvenement(
                commandePayee("evt-vide", List.of(), Map.of("numeroCommande", "CMD-1"))))
                .isInstanceOf(EvenementInvalideException.class);
    }

    @Test
    void lectureEtCompteurDeNonLues() {
        service.traiterEvenement(commandePayee("evt-a", List.of("client-lecture"), Map.of("numeroCommande", "A")));
        Notification b = service.traiterEvenement(
                commandePayee("evt-b", List.of("client-lecture"), Map.of("numeroCommande", "B"))).get(0);
        assertThat(service.compterNonLues("client-lecture")).isEqualTo(2);

        service.marquerLue(b.getId(), "client-lecture");
        assertThat(service.compterNonLues("client-lecture")).isEqualTo(1);

        service.marquerToutesLues("client-lecture");
        assertThat(service.compterNonLues("client-lecture")).isZero();
    }
}
