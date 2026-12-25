package tn.esprit.catalogue.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

	// Le Catalogue publie ici ; chaque consommateur declare et lie SA propre file (I-7, I-9)
	public static final String CATALOGUE_EXCHANGE = "catalogue.events";
	// Echange de Commandes : le Catalogue y lie sa file (I-8)
	public static final String COMMANDES_EXCHANGE = "commandes.events";
	public static final String ANNULATION_QUEUE = "catalogue.commande-annulee";
	private static final String ANNULATION_DLQ = ANNULATION_QUEUE + ".dlq";

	@Bean
	TopicExchange catalogueEvents() {
		return new TopicExchange(CATALOGUE_EXCHANGE);
	}

	@Bean
	TopicExchange commandesEvents() {
		return new TopicExchange(COMMANDES_EXCHANGE);
	}

	// un message illisible ou en echec repete va dans la .dlq au lieu de tourner en boucle ou d'etre perdu
	@Bean
	Queue annulationQueue() {
		return QueueBuilder.durable(ANNULATION_QUEUE).deadLetterExchange("").deadLetterRoutingKey(ANNULATION_DLQ).build();
	}

	@Bean
	Queue annulationDeadLetterQueue() {
		return QueueBuilder.durable(ANNULATION_DLQ).build();
	}

	@Bean
	Binding annulationBinding() {
		return BindingBuilder.bind(annulationQueue()).to(commandesEvents()).with("commande.annulee");
	}

	// I-7 : la file du service commun est declaree des maintenant, sinon les evenements publies
	// avant son premier demarrage seraient perdus. Il n'a plus qu'a l'ecouter.
	@Bean
	Queue serviceCommunQueue() {
		return QueueBuilder.durable("service-commun.produits").build();
	}

	@Bean
	Binding serviceCommunBinding() {
		return BindingBuilder.bind(serviceCommunQueue()).to(catalogueEvents()).with("produit.*");
	}

	@Bean
	MessageConverter jsonMessageConverter(ObjectMapper mapper) {
		return new Jackson2JsonMessageConverter(mapper);
	}
}
