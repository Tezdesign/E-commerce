package tn.esprit.catalogue.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.catalogue.messaging.Evenements.EvenementCatalogue;

import java.nio.charset.StandardCharsets;

// Broker en panne : la modification reste en base et la publication est retentee jusqu'a reussir.
// ponytail: un evenement peut partir deux fois (les consommateurs dedoublonnent avec eventId) ;
// avec plusieurs instances du Catalogue, verrouiller les lignes lues pour limiter ces doublons
@Component
@EnableScheduling
public class PublicationEvenements {

	private static final Logger log = LoggerFactory.getLogger(PublicationEvenements.class);

	private final EvenementEnAttenteRepository attente;
	private final RabbitTemplate rabbitTemplate;
	private final ObjectMapper mapper;

	PublicationEvenements(EvenementEnAttenteRepository attente, RabbitTemplate rabbitTemplate, ObjectMapper mapper) {
		this.attente = attente;
		this.rabbitTemplate = rabbitTemplate;
		this.mapper = mapper;
	}

	// synchrone, donc dans la transaction de la modification : les deux sont enregistres, ou aucun
	@EventListener
	public void enregistrer(EvenementCatalogue evenement) throws JsonProcessingException {
		attente.save(new EvenementEnAttente(evenement.cle(), mapper.writeValueAsString(evenement)));
	}

	@Scheduled(initialDelayString = "${catalogue.publication.delai-ms:5000}",
			fixedDelayString = "${catalogue.publication.delai-ms:5000}")
	public void envoyer() {
		for (EvenementEnAttente evenement : attente.findTop100ByOrderById()) {
			Message message = MessageBuilder.withBody(evenement.getContenu().getBytes(StandardCharsets.UTF_8))
					.setContentType(MessageProperties.CONTENT_TYPE_JSON)
					.setContentEncoding(StandardCharsets.UTF_8.name())
					.build();
			try {
				// attend l'accuse de reception du broker avant de supprimer
				rabbitTemplate.invoke(canal -> {
					canal.send(RabbitMQConfig.CATALOGUE_EXCHANGE, evenement.getCle(), message);
					canal.waitForConfirmsOrDie(5000);
					return null;
				});
			} catch (AmqpException e) {
				log.warn("RabbitMQ indisponible, nouvel essai plus tard : {}", e.getMessage());
				return; // on garde l'ordre des evenements
			}
			attente.delete(evenement);
			log.info("Evenement publié : {} {}", evenement.getCle(), evenement.getContenu());
		}
	}
}
