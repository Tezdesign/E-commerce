package tn.esprit.catalogue.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.esprit.catalogue.messaging.Evenements.EvenementCatalogue;

// Publie APRES le commit : aucune annonce pour une modification annulee
@Component
public class PublicationEvenements {

	private static final Logger log = LoggerFactory.getLogger(PublicationEvenements.class);

	private final RabbitTemplate rabbitTemplate;

	public PublicationEvenements(RabbitTemplate rabbitTemplate) {
		this.rabbitTemplate = rabbitTemplate;
	}

	@TransactionalEventListener
	public void publier(EvenementCatalogue evenement) {
		try {
			rabbitTemplate.convertAndSend(RabbitMQConfig.CATALOGUE_EXCHANGE, evenement.cle(), evenement);
			log.info("Evenement publié : {} {}", evenement.cle(), evenement);
		} catch (AmqpException e) {
			// ponytail: evenement perdu si le broker est down, table outbox si la livraison doit etre garantie
			log.warn("RabbitMQ indisponible, événement non envoyé : {}", evenement);
		}
	}
}
