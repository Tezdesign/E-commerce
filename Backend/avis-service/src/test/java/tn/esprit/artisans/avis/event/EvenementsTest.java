package tn.esprit.artisans.avis.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.artisans.avis.config.RabbitMQConfig;
import tn.esprit.artisans.avis.dto.AvisRequest;
import tn.esprit.artisans.avis.dto.Lecteur;
import tn.esprit.artisans.avis.entity.Avis;
import tn.esprit.artisans.avis.entity.EvenementSortant;
import tn.esprit.artisans.avis.entity.StatutAvis;
import tn.esprit.artisans.avis.exception.EvenementInvalideException;
import tn.esprit.artisans.avis.repository.EvenementSortantRepository;
import tn.esprit.artisans.avis.service.IAvisService;
import tn.esprit.artisans.avis.service.IProduitService;
import tn.esprit.artisans.avis.simulation.CommandesSimulees;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Contrat des événements : ce qu'Avis publie (I-11) et ce qu'il lit de Catalogue (I-7). */
@SpringBootTest
@Transactional
class EvenementsTest {

    private static final Instant T0 = Instant.parse("2026-12-27T10:00:00Z");

    @Autowired
    private IAvisService avisService;
    @Autowired
    private IProduitService produitService;
    @Autowired
    private CommandesSimulees commandes;
    @Autowired
    private EvenementSortantRepository evenements;
    @Autowired
    private ObjectMapper mapper;

    @Test
    void chaqueChangementDeNotePrepareUnEvenementAvisPublie() {
        produitService.appliquer("produit.cree", new ProduitEvenement("e", T0, 701L, "Vase", "artisan-7", "ACTIF"));
        commandes.livrer("c1", 701L);
        Avis avis = avisService.publier(new AvisRequest(701L, 4, null, "Bien"), new Lecteur("c1", "Amira", false));

        // Champs lus par le service intelligence : produitId, moyenne, nombreAvis, occurredAt (date ISO)
        JsonNode e = dernier();
        assertThat(e.get("eventId").asString()).isNotBlank();
        assertThat(Instant.parse(e.get("occurredAt").asString())).isBeforeOrEqualTo(Instant.now());
        assertThat(e.get("produitId").asLong()).isEqualTo(701);
        assertThat(e.get("moyenne").asDouble()).isEqualTo(4.0);
        assertThat(e.get("nombreAvis").asLong()).isEqualTo(1);
        assertThat(e.get("nouvelAvis").asBoolean()).isTrue();
        assertThat(e.get("artisanId").asString()).isEqualTo("artisan-7");

        avisService.moderer(avis.getId(), StatutAvis.MASQUE);
        e = dernier();
        assertThat(e.get("moyenne").isNull()).isTrue();
        assertThat(e.get("nombreAvis").asLong()).isZero();
        assertThat(e.get("nouvelAvis").asBoolean()).isFalse();

        // Décision identique : la note ne change pas, aucun événement de plus
        long avant = evenements.count();
        avisService.moderer(avis.getId(), StatutAvis.MASQUE);
        assertThat(evenements.count()).isEqualTo(avant);
    }

    @Test
    void lUnEvenementDuCatalogueEstLuAvecSesChampsEnPlus() {
        String json = """
                {"eventId":"9f","occurredAt":"2026-12-27T10:00:00.123Z","produitId":702,"nom":"Plat","description":"d",
                 "prix":45.5,"categorieId":3,"categorieNom":"Poterie","artisanId":"a","statut":"MASQUE","images":["x"]}
                """;
        Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON).build();
        message.getMessageProperties().setInferredArgumentType(ProduitEvenement.class);

        ProduitEvenement e = (ProduitEvenement) new RabbitMQConfig().jsonMessageConverter().fromMessage(message);
        assertThat(e.produitId()).isEqualTo(702);
        produitService.appliquer("produit.modifie", e);
        assertThat(produitService.estRetire(702L)).isTrue(); // masqué dans Catalogue
    }

    @Test
    void unEvenementEnRetardEstIgnoreEtUnEvenementIncompletRejete() {
        produitService.appliquer("produit.supprime", new ProduitEvenement("2", T0.plusSeconds(5), 703L, null, null, null));
        produitService.appliquer("produit.cree", new ProduitEvenement("1", T0, 703L, "Vase", "a", "ACTIF"));
        assertThat(produitService.estRetire(703L)).isTrue();

        assertThatThrownBy(() -> produitService.appliquer("produit.cree",
                new ProduitEvenement("3", T0, null, "x", "a", "ACTIF"))).isInstanceOf(EvenementInvalideException.class);
    }

    @Test
    void brokerEnPanneLEvenementResteEnAttentePuisPart() {
        EvenementSortantRepository depot = mock(EvenementSortantRepository.class);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        EvenementSortant evenement = new EvenementSortant("avis.publie", "{}");
        when(depot.findTop100ByPublieLeIsNullOrderById()).thenReturn(List.of(evenement));
        when(rabbit.invoke(any())).thenThrow(new AmqpConnectException(new java.net.ConnectException("arrêté")))
                .thenReturn(null);
        BoiteEnvoi boite = new BoiteEnvoi(depot, rabbit);

        boite.envoyer();
        assertThat(evenement.getPublieLe()).isNull();
        boite.envoyer();
        assertThat(evenement.getPublieLe()).isNotNull();
    }

    private JsonNode dernier() {
        return mapper.readTree(evenements.findTop10ByOrderByIdDesc().get(0).getContenu());
    }
}
