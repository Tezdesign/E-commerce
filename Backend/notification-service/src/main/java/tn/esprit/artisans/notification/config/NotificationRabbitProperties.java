package tn.esprit.artisans.notification.config;

import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriétés "app.rabbitmq.*" de application.properties.
 *
 * @param exchange    exchange topic partagé où les services publient leurs événements
 * @param queue       file propre au service Notifications
 * @param routingKeys clés écoutées (ex. commande.*, livraison.*)
 * @param queueGroupe    file des événements au format du groupe
 * @param liaisonsGroupe exchange de chaque service -> clés écoutées
 * @param exchangeCommun exchange du service intelligence (utilisé par la simulation)
 */
@ConfigurationProperties(prefix = "app.rabbitmq")
public record NotificationRabbitProperties(String exchange, String queue, List<String> routingKeys,
                                           String queueGroupe, Map<String, List<String>> liaisonsGroupe,
                                           String exchangeCommun) {

    public String deadLetterExchange() {
        return queue + ".dlx";
    }

    public String deadLetterQueue() {
        return queue + ".dlq";
    }
}
