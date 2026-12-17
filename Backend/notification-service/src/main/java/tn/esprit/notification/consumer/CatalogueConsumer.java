package tn.esprit.notification.consumer;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import tn.esprit.notification.config.RabbitMQConfig;

@Service
public class CatalogueConsumer {

	@RabbitListener(queues = RabbitMQConfig.CATEGORIE_QUEUE)
	public void recevoirNotification(String message) {
		System.out.println("===========================");
		System.out.println("    NOUVELLE NOTIFICATION   ");
		System.out.println("===========================");
		System.out.println(message);
		System.out.println("===========================");
	}
}
