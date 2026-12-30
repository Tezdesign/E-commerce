package tn.esprit.artisans.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.artisans.notification.config.RabbitMQConfig;
import tn.esprit.artisans.notification.config.SecurityConfig;
import tn.esprit.artisans.notification.entity.Notification;
import tn.esprit.artisans.notification.entity.StatutNotification;
import tn.esprit.artisans.notification.repository.NotificationRepository;
import tn.esprit.artisans.notification.service.INotificationService;

/** Événements au format de la fiche du groupe (service intelligence). */
@SpringBootTest
@Transactional
class EvenementGroupeTest {

    private static final String CLIENT = "client-groupe";

    @Autowired
    private EvenementListener listener;

    @Autowired
    private NotificationRepository repository;

    @Autowired
    private INotificationService service;

    private void recevoir(String cle, String json) {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setInferredArgumentType(EvenementGroupe.class);
        listener.recevoirGroupe((EvenementGroupe) new RabbitMQConfig().jsonMessageConverter()
                .fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), props)), cle);
    }

    private List<Notification> recues() {
        return repository.findAll().stream().filter(n -> CLIENT.equals(n.getDestinataireId())).toList();
    }

    private void commandePayee(long commandeId) {
        recevoir("commande.payee", """
                {"eventId":"g-payee-%d","occurredAt":"2026-12-25T10:00:00Z","commandeId":%d,"clientId":"%s",
                 "lignes":[{"produitId":"p1","quantite":2,"prixUnitaire":45.5}]}
                """.formatted(commandeId, commandeId, CLIENT));
    }

    @Test
    void commandePayeePuisLivraisonTermineeRetrouveLeClient() {
        commandePayee(9001);
        recevoir("livraison.terminee", """
                {"eventId":"g-livree","occurredAt":"2026-12-25T11:00:00Z","commandeId":9001}
                """);

        assertThat(recues()).allMatch(n -> n.getStatut() == StatutNotification.DISPONIBLE)
                .extracting(Notification::getContenu).containsExactly(
                        "Votre commande n°9001 est payée. Merci pour votre achat !",
                        "Votre colis de la commande n°9001 a été livré. Vous pouvez laisser un avis sur vos produits.");
    }

    @Test
    void departDuColisPrevientLeClient() {
        commandePayee(9003);
        recevoir("livraison.demarree", """
                {"eventId":"g-route","occurredAt":"2026-12-25T11:00:00Z","commandeId":9003}
                """);

        assertThat(recues()).extracting(Notification::getTitre).containsExactly("Paiement confirmé", "Colis en route");
        assertThat(recues()).extracting(Notification::getContenu)
                .contains("Votre colis de la commande n°9003 est en cours de livraison.");
    }

    @Test
    void commandeAnnuleeSansClientIdRetrouveLeClient() {
        commandePayee(9002);
        recevoir("commande.annulee", "{\"eventId\":\"g-annulee\",\"commandeId\":9002,\"lignes\":[]}");

        assertThat(recues()).extracting(Notification::getTitre).containsExactly("Paiement confirmé", "Commande annulée");
    }

    @Test
    void clientInconnuEstReessayeMaisEvenementIncompletEstRejete() {
        assertThatThrownBy(() -> recevoir("livraison.terminee", "{\"eventId\":\"g-x\",\"commandeId\":999999}"))
                .isInstanceOf(IllegalStateException.class)
                .matches(RabbitMQConfig::doitReessayer);
        assertThatThrownBy(() -> recevoir("commande.payee", "{\"commandeId\":1,\"clientId\":\"c\"}"))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void suggestionCreeUneNotificationSansDoublon() {
        String json = """
                {"eventId":"g-sugg","clientId":"%s","produits":[{"produitId":"1","nom":"Tapis de Kairouan"},
                 {"produitId":"2","nom":"Vase de Nabeul"}]}
                """.formatted(CLIENT);
        recevoir("suggestion.prete", json);
        recevoir("suggestion.prete", json);

        assertThat(recues()).extracting(Notification::getContenu)
                .containsExactly("Ces produits pourraient vous plaire : Tapis de Kairouan, Vase de Nabeul.");
    }

    @Test
    void dixProduitsSontResumes() {
        String produits = String.join(",", IntStream.rangeClosed(1, 10)
                .mapToObj(i -> "{\"produitId\":" + i + ",\"nom\":\"P" + i + "\"}").toList());
        recevoir("suggestion.prete", "{\"eventId\":\"g-dix\",\"clientId\":\"" + CLIENT + "\",\"produits\":[" + produits + "]}");

        assertThat(recues().get(0).getContenu()).endsWith("P1, P2, P3 et 7 autres.");
    }

    @Test
    void leRefusNeBloqueQueLesSuggestions() {
        String json = "{\"eventId\":\"%s\",\"clientId\":\"" + CLIENT + "\",\"produits\":[{\"nom\":\"Tapis\"}]}";
        service.choisirSuggestions(CLIENT, false);
        recevoir("suggestion.prete", json.formatted("g-refus"));
        assertThat(recues()).isEmpty();

        commandePayee(9003);
        assertThat(recues()).hasSize(1);

        service.choisirSuggestions(CLIENT, true);
        recevoir("suggestion.prete", json.formatted("g-ok"));
        assertThat(recues()).hasSize(2);
    }

    @Test
    void stockBasPrevientLArtisan() {
        // message tel que publié par le Catalogue
        recevoir("stock.bas", """
                {"eventId":"g-stock","occurredAt":"2026-12-25T20:42:29Z","produitId":2,"artisanId":"%s",
                 "quantiteDisponible":0,"seuilAlerte":1}
                """.formatted(CLIENT));

        assertThat(recues()).extracting(Notification::getContenu)
                .containsExactly("Il ne reste que 0 unité(s) du produit n°2.");
    }

    @Test
    void produitRetireParLAdminPrevientLArtisan() {
        recevoir("retrait.produit", """
                {"eventId":"g-retrait","occurredAt":"2026-12-29T14:00:00Z","produitId":2,"artisanId":"%s","nom":"Tapis"}
                """.formatted(CLIENT));

        assertThat(recues()).extracting(Notification::getContenu).containsExactly(
                "L'administrateur a retiré votre produit « Tapis » de la boutique. "
                        + "Vous pouvez le remettre en vente depuis « Mes produits ».");
    }

    @Test
    void leRoleAdminDuRealmDonneLAdministration() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("s")
                .claim("realm_access", java.util.Map.of("roles", List.of("ADMIN"))).build();
        assertThat(new SecurityConfig().keycloakJwtConverter().convert(jwt).getAuthorities())
                .extracting(GrantedAuthority::getAuthority).contains("ROLE_admin");
    }

    @Test
    void lesRolesDuGroupeSontReconnus() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("s")
                .claim("realm_access", java.util.Map.of("roles", List.of("CLIENT", "ARTISAN"))).build();
        assertThat(new SecurityConfig().keycloakJwtConverter().convert(jwt).getAuthorities())
                .extracting(GrantedAuthority::getAuthority).contains("ROLE_user").doesNotContain("ROLE_admin");
    }
}
