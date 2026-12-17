package tn.esprit.notification.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

	public static final String CATEGORIE_QUEUE = "categorieQueue";

	@Bean
	public Queue categorieQueue() {
		return new Queue(CATEGORIE_QUEUE, true);
	}
}
