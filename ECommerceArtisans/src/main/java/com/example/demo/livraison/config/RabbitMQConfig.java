package com.example.demo.livraison.config;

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
