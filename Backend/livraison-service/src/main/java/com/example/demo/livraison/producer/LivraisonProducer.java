package com.example.demo.livraison.producer;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import com.example.demo.livraison.config.RabbitMQConfig;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class LivraisonProducer {

    private final RabbitTemplate rabbitTemplate;

    public void envoyerNotification(String message) {
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.LIVRAISON_QUEUE, message);
            log.info("Notification envoyée à RabbitMQ : {}", message);
        } catch (AmqpException e) {
            // Une panne de RabbitMQ ne doit pas bloquer la livraison :
            // l'opération métier est déjà enregistrée en base.
            log.error("Échec de publication RabbitMQ (message perdu) : {}", message, e);
        }
    }

    // I-5 : événement JSON { eventId, occurredAt, commandeId }
    public void publierLivraisonTerminee(Long commandeId) {
        publier(RabbitMQConfig.LIVRAISON_TERMINEE_KEY, commandeId);
    }

    // Notifications prévient le client : « colis en route »
    public void publierLivraisonDemarree(Long commandeId) {
        publier(RabbitMQConfig.LIVRAISON_DEMARREE_KEY, commandeId);
    }

    public void publierColisCollecte(Long commandeId) {
        publier(RabbitMQConfig.LIVRAISON_COLLECTEE_KEY, commandeId);
    }

    /** Alerte pour le livreur : type = LIVREUR_COLIS_AFFECTE ou LIVREUR_COLIS_ANNULE. */
    public void prevenirLivreur(String type, String destinataireId, Long commandeId, String codeSuivi) {
        String json = String.format("{\"evenementId\":\"%s\",\"type\":\"%s\",\"destinataireIds\":[\"%s\"],"
                        + "\"commandeId\":%d,\"donnees\":{\"codeSuivi\":\"%s\"},\"dateEvenement\":\"%s\"}",
                UUID.randomUUID(), type, destinataireId, commandeId, codeSuivi, Instant.now());
        Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        try {
            rabbitTemplate.send(RabbitMQConfig.NOTIFICATIONS_EXCHANGE, RabbitMQConfig.LIVREUR_KEY, message);
            log.info("Alerte livreur publiée : {}", json);
        } catch (AmqpException e) {
            log.error("Alerte livreur perdue : {}", json, e);
        }
    }

    private void publier(String cle, Long commandeId) {
        String json = String.format("{\"eventId\":\"%s\",\"occurredAt\":\"%s\",\"commandeId\":%d}",
                UUID.randomUUID(), Instant.now(), commandeId);
        Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        try {
            rabbitTemplate.send(RabbitMQConfig.LIVRAISONS_EXCHANGE, cle, message);
            log.info("Événement {} publié : {}", cle, json);
        } catch (AmqpException e) {
            log.error("Échec de publication {} (événement perdu) : {}", cle, json, e);
        }
    }
}
