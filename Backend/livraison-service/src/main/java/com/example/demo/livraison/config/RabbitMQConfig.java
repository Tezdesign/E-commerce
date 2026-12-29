package com.example.demo.livraison.config;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.amqp.core.TopicExchange;

@Configuration
public class RabbitMQConfig {

    public static final String LIVRAISON_QUEUE = "livraisonQueue";

    // Événements métier destinés au service intelligence (I-5)
    public static final String LIVRAISONS_EXCHANGE = "livraisons.events";
    public static final String LIVRAISON_TERMINEE_KEY = "livraison.terminee";
    public static final String LIVRAISON_DEMARREE_KEY = "livraison.demarree";
    public static final String LIVRAISON_COLLECTEE_KEY = "livraison.collectee";

    // Notifications : message qui nomme son destinataire (clé livraison.*, déjà écoutée)
    public static final String NOTIFICATIONS_EXCHANGE = "ecommerce.events";
    public static final String LIVREUR_KEY = "livraison.livreur";

    @Bean
    public TopicExchange notificationsExchange() {
        return new TopicExchange(NOTIFICATIONS_EXCHANGE, true, false);
    }

    // Événements de Commandes : une seule file, pour que "payée" soit traitée avant "annulée"
    public static final String COMMANDES_QUEUE = "livraison.commandes";

    @Bean
    public Declarables liaisonsCommandes() {
        TopicExchange commandes = new TopicExchange("commandes.events");
        Queue file = new Queue(COMMANDES_QUEUE, true);
        return new Declarables(commandes, file,
                BindingBuilder.bind(file).to(commandes).with("commande.payee"),
                BindingBuilder.bind(file).to(commandes).with("commande.annulee"));
    }

    @Bean
    public TopicExchange livraisonsExchange() {
        return new TopicExchange(LIVRAISONS_EXCHANGE, true, false);
    }

    // Queue durable. Elle est déclarée ici (côté producteur) pour qu'un message
    // publié ne soit jamais perdu faute de queue, même si le consommateur
    // (ex. le microservice Notification) n'a pas encore démarré.
    @Bean
    public Queue livraisonQueue() {
        return new Queue(LIVRAISON_QUEUE, true);
    }
}
