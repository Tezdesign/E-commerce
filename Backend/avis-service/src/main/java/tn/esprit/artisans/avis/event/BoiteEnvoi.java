package tn.esprit.artisans.avis.event;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.artisans.avis.config.RabbitMQConfig;
import tn.esprit.artisans.avis.entity.EvenementSortant;
import tn.esprit.artisans.avis.repository.EvenementSortantRepository;

/**
 * Envoie à RabbitMQ les événements enregistrés en base (même principe que Catalogue).
 * Broker en panne : rien n'est perdu, l'envoi reprend au passage suivant, dans l'ordre.
 * Un événement peut partir deux fois : les consommateurs s'appuient sur occurredAt / eventId.
 */
@Component
@ConditionalOnProperty(name = "app.rabbitmq.actif", havingValue = "true")
public class BoiteEnvoi {

    private static final Logger log = LoggerFactory.getLogger(BoiteEnvoi.class);
    private static final long DELAI_ACCUSE_MS = 5000;
    private static final int CONSERVATION_JOURS = 7;

    private final EvenementSortantRepository repository;
    private final RabbitTemplate rabbitTemplate;

    public BoiteEnvoi(EvenementSortantRepository repository, RabbitTemplate rabbitTemplate) {
        this.repository = repository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(initialDelay = 3000, fixedDelayString = "${app.rabbitmq.delai-envoi-ms:2000}")
    public void envoyer() {
        for (EvenementSortant evenement : repository.findTop100ByPublieLeIsNullOrderById()) {
            Message message = MessageBuilder.withBody(evenement.getContenu().getBytes(StandardCharsets.UTF_8))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding(StandardCharsets.UTF_8.name())
                    .build();
            try {
                // Attend l'accusé de réception du broker avant de marquer l'événement comme publié
                rabbitTemplate.invoke(canal -> {
                    canal.send(RabbitMQConfig.EXCHANGE_AVIS, evenement.getCle(), message);
                    canal.waitForConfirmsOrDie(DELAI_ACCUSE_MS);
                    return null;
                });
            } catch (AmqpException e) {
                log.warn("RabbitMQ indisponible, nouvel essai plus tard : {}", e.getMessage());
                return; // on garde l'ordre des événements
            }
            evenement.marquerPublie();
            repository.save(evenement);
            log.info("Événement publié : {} {}", evenement.getCle(), evenement.getContenu());
        }
    }

    @Scheduled(initialDelay = 60_000, fixedDelay = 3_600_000)
    @Transactional
    public void purger() {
        repository.purger(LocalDateTime.now().minusDays(CONSERVATION_JOURS));
    }
}
