package com.example.demo.livraison.consumer;

import com.example.demo.livraison.config.RabbitMQConfig;
import com.example.demo.livraison.service.interfaceLivreson;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Commande payée : la livraison est créée. Commande annulée : elle est annulée. */
@Service
@RequiredArgsConstructor
public class CommandeConsumer {

    private final interfaceLivreson service;
    private final JsonMapper json;

    @RabbitListener(queues = RabbitMQConfig.COMMANDES_QUEUE)
    public void recevoir(Message message) {
        JsonNode e = json.readTree(message.getBody());
        long commandeId = e.path("commandeId").asLong(0);
        if (commandeId == 0) {
            return;
        }
        if ("commande.annulee".equals(message.getMessageProperties().getReceivedRoutingKey())) {
            service.annulerDepuisCommande(commandeId);
        } else {
            service.creerDepuisCommande(commandeId, texte(e, "clientId"), texte(e, "adresseLivraison"),
                    texte(e, "destinataireNom"), texte(e, "destinataireTelephone"), texte(e, "adresseCollecte"));
        }
    }

    private static String texte(JsonNode e, String champ) {
        JsonNode v = e.path(champ);
        return v.isString() ? v.asString() : null;
    }
}
