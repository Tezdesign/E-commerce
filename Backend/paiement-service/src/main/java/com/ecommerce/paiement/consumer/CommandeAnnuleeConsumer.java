package com.ecommerce.paiement.consumer;

import com.ecommerce.paiement.config.RabbitMQConfig;
import com.ecommerce.paiement.service.RemboursementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Consommateur RabbitMQ : recoit l'evenement CommandeAnnulee de Commandes (JSON avec "commandeId")
 * et rembourse automatiquement ce qui reste a rembourser.
 * Idempotent : si le meme message arrive deux fois, le second ne rembourse rien.
 */
@Service
public class CommandeAnnuleeConsumer {

    private static final Logger log = LoggerFactory.getLogger(CommandeAnnuleeConsumer.class);

    private final RemboursementService remboursementService;

    private final JsonMapper json;

    public CommandeAnnuleeConsumer(RemboursementService remboursementService, JsonMapper json) {
        this.remboursementService = remboursementService;
        this.json = json;
    }

    @RabbitListener(queues = RabbitMQConfig.COMMANDE_ANNULEE_QUEUE)
    public void recevoirCommandeAnnulee(Message message) {
        String commandeId = json.readTree(message.getBody()).path("commandeId").asString("");
        System.out.println("===========================");
        System.out.println(" COMMANDE ANNULEE RECUE    ");
        System.out.println("===========================");
        System.out.println("Commande : " + commandeId);
        if (commandeId.isEmpty()) {
            log.warn("Message CommandeAnnulee vide, ignore");
            return;
        }
        String resultat = remboursementService.rembourserCommandeAnnulee(commandeId);
        System.out.println(resultat);
        System.out.println("===========================");
    }
}
