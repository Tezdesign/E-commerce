package tn.esprit.catalogue.messaging;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

	public static final String CATEGORIE_QUEUE = "categorieQueue";

	// Meme declaration (durable) que cote Notifications : RabbitMQ ignore la redeclaration identique.
	// Ainsi le message n'est jamais perdu, meme si le Catalogue demarre avant Notifications.
	@Bean
	public Queue categorieQueue() {
		return new Queue(CATEGORIE_QUEUE, true);
	}
}
