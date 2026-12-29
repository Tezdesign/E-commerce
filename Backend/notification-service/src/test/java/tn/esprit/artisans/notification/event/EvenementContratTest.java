package tn.esprit.artisans.notification.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.core.MessageProperties;

import tn.esprit.artisans.notification.config.RabbitMQConfig;
import tn.esprit.artisans.notification.entity.TypeNotification;

/** Vérifie qu'un message JSON publié par un autre service est bien converti, sans en-tête __TypeId__. */
class EvenementContratTest {

    @Test
    void leJsonDUnProducteurEstConvertiEnEvenementMetier() {
        String json = """
                {
                  "evenementId": "5b1c8e0a-1111-2222-3333-444455556666",
                  "type": "COMMANDE_PAYEE",
                  "destinataireIds": ["client-1"],
                  "commandeId": 154,
                  "donnees": { "numeroCommande": "CMD-154" },
                  "dateEvenement": "2026-12-19T10:15:00Z"
                }
                """;
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setInferredArgumentType(EvenementMetier.class);

        Object resultat = new RabbitMQConfig().jsonMessageConverter()
                .fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), props));

        assertThat(resultat).isInstanceOf(EvenementMetier.class);
        EvenementMetier evt = (EvenementMetier) resultat;
        assertThat(evt.type()).isEqualTo(TypeNotification.COMMANDE_PAYEE);
        assertThat(evt.destinataireIds()).containsExactly("client-1");
        assertThat(evt.donnees()).containsEntry("numeroCommande", "CMD-154");
        assertThat(evt.dateEvenement()).isNotNull();
    }

    /** Alerte du livreur, telle que Livraison l'écrit (LivraisonProducer.prevenirLivreur). */
    @Test
    void lAlerteLivreurDeLivraisonEstLue() {
        String json = "{\"evenementId\":\"e-1\",\"type\":\"LIVREUR_COLIS_AFFECTE\",\"destinataireIds\":[\"sub-livreur\"],"
                + "\"commandeId\":33,\"donnees\":{\"codeSuivi\":\"LIV-1\"},\"dateEvenement\":\"2026-12-29T12:00:00.123456Z\"}";
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setInferredArgumentType(EvenementMetier.class);

        EvenementMetier evt = (EvenementMetier) new RabbitMQConfig().jsonMessageConverter()
                .fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), props));

        assertThat(evt.type()).isEqualTo(TypeNotification.LIVREUR_COLIS_AFFECTE);
        assertThat(evt.destinataireIds()).containsExactly("sub-livreur");
        assertThat(evt.commandeId()).isEqualTo(33L);
    }

    @Test
    void unMessageInvalideNEstPasReessaye() {
        assertThat(RabbitMQConfig.doitReessayer(new RuntimeException("listener",
                new AmqpRejectAndDontRequeueException("evenementId manquant")))).isFalse();
        assertThat(RabbitMQConfig.doitReessayer(new MessageConversionException("JSON illisible"))).isFalse();
        assertThat(RabbitMQConfig.doitReessayer(new RuntimeException("listener",
                new org.springframework.messaging.converter.MessageConversionException("texte brut")))).isFalse();
        assertThat(RabbitMQConfig.doitReessayer(new RuntimeException("base indisponible"))).isTrue();
    }
}
