package com.ecommerce.paiement.producer;

import java.nio.charset.StandardCharsets;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;

import com.ecommerce.paiement.config.RabbitMQConfig;
import com.ecommerce.paiement.event.PaiementConfirmeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Producteur RabbitMQ :
 * - message texte dans paiementQueue (Notifications) ;
 * - evenement PaiementConfirme en JSON sur l echange paiements.events, cle paiement.confirme (service intelligence, I-6).
 *
 * Deux choix importants pour un paiement :
 * 1. Envoi APRES le commit MySQL : on n'annonce jamais un paiement que la base aurait annule (rollback).
 * 2. Broker en panne : l'erreur est journalisee mais le paiement n'echoue pas (slide 23 :
 *    "Broker en panne : PaiementConfirme n'est pas publie et la notification manque").
 */
@Service
public class PaiementProducer {

    private static final Logger log = LoggerFactory.getLogger(PaiementProducer.class);

    private final RabbitTemplate rabbitTemplate;

    public PaiementProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerNotification(String message) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publier(message);
                }
            });
        } else {
            publier(message);
        }
    }

    /**
     * Service intelligence (I-6) : publie PaiementConfirme en JSON sur paiements.events,
     * cle paiement.confirme, APRES le commit (meme regle que la notification texte).
     * Le convertisseur global n'est pas modifie : seul ce message est en JSON.
     */
    public void publierPaiementConfirme(PaiementConfirmeEvent evenement) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    envoyerJson(evenement);
                }
            });
        } else {
            envoyerJson(evenement);
        }
    }

    private void envoyerJson(PaiementConfirmeEvent evenement) {
        try {
            MessageProperties proprietes = new MessageProperties();
            proprietes.setContentType(MessageProperties.CONTENT_TYPE_JSON);
            proprietes.setContentEncoding(StandardCharsets.UTF_8.name());
            proprietes.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            proprietes.setMessageId(evenement.eventId());
            proprietes.setType("PaiementConfirme");
            Message message = new Message(evenement.toJson().getBytes(StandardCharsets.UTF_8), proprietes);
            rabbitTemplate.send(RabbitMQConfig.PAIEMENTS_EXCHANGE, RabbitMQConfig.CLE_PAIEMENT_CONFIRME, message);
            log.info("PaiementConfirme publie sur {} ({}) : {}", RabbitMQConfig.PAIEMENTS_EXCHANGE,
                    RabbitMQConfig.CLE_PAIEMENT_CONFIRME, evenement.toJson());
        } catch (AmqpException ex) {
            // Meme regle que la notification : le paiement ne doit pas echouer si le broker est en panne
            log.warn("RabbitMQ indisponible, PaiementConfirme non publie pour la commande {} ({})",
                    evenement.commandeId(), ex.getMessage());
        }
    }

    private void publier(String message) {
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.PAIEMENT_QUEUE, message);
            System.out.println("Notification envoyee a RabbitMQ : " + message);
        } catch (AmqpException ex) {
            log.warn("RabbitMQ indisponible, notification non publiee : {} ({})", message, ex.getMessage());
        }
    }
}
