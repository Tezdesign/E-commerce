package tn.esprit.catalogue.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class CatalogueProducer {

	private static final Logger log = LoggerFactory.getLogger(CatalogueProducer.class);

	private final RabbitTemplate rabbitTemplate;

	public CatalogueProducer(RabbitTemplate rabbitTemplate) {
		this.rabbitTemplate = rabbitTemplate;
	}

	public void envoyerNotification(String message) {
		try {
			rabbitTemplate.convertAndSend(RabbitMQConfig.CATEGORIE_QUEUE, message);
			log.info("Notification envoyée à RabbitMQ : {}", message);
		} catch (AmqpException e) {
			// La categorie est deja en base : une panne du broker ne doit pas faire echouer la requete REST.
			// ponytail: message perdu si le broker est down, outbox pattern si on veut une garantie de livraison
			log.warn("RabbitMQ indisponible, notification non envoyée : {}", message);
		}
	}
}
