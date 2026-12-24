package tn.esprit.commun.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.commun.modele.Consultation;
import tn.esprit.commun.modele.ProduitIndexe;
import tn.esprit.commun.modele.Suggestion;
import tn.esprit.commun.recommandation.Recommandations;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

// I-12 : au plus une suggestion par client tous les 7 jours, pour les clients actifs de la semaine
@Component
public class EnvoiSuggestions {

	private static final Logger log = LoggerFactory.getLogger(EnvoiSuggestions.class);

	record Produit(Long produitId, String nom) {
	}

	record SuggestionPrete(String eventId, Instant occurredAt, String clientId, List<Produit> produits) {
	}

	private final MongoTemplate mongo;
	private final RabbitTemplate rabbit;
	private final Recommandations recommandations;

	EnvoiSuggestions(MongoTemplate mongo, RabbitTemplate rabbit, Recommandations recommandations) {
		this.mongo = mongo;
		this.rabbit = rabbit;
		this.recommandations = recommandations;
	}

	@Scheduled(cron = "${commun.suggestions.cron}", zone = "Africa/Tunis")
	public void envoyer() {
		Instant semaine = Instant.now().minus(Duration.ofDays(7));
		for (String clientId : mongo.findDistinct(query(where("consulteLe").gte(semaine)), "clientId",
				Consultation.class, String.class)) {
			if (mongo.exists(query(where("clientId").is(clientId).and("envoyeeLe").gte(semaine)), Suggestion.class)) {
				continue;
			}
			List<ProduitIndexe> produits = recommandations.pour(clientId).stream().limit(3).toList();
			if (produits.isEmpty()) {
				continue;
			}
			SuggestionPrete evenement = new SuggestionPrete(UUID.randomUUID().toString(), Instant.now(), clientId,
					produits.stream().map(p -> new Produit(p.produitId(), p.nom())).toList());
			try {
				rabbit.invoke(canal -> {
					canal.convertAndSend(RabbitMQConfig.EXCHANGE, "suggestion.prete", evenement);
					canal.waitForConfirmsOrDie(5000);
					return null;
				});
			} catch (AmqpException e) {
				log.warn("RabbitMQ indisponible, suggestions reportées : {}", e.getMessage());
				return;
			}
			mongo.insert(new Suggestion(null, clientId, produits.stream().map(ProduitIndexe::produitId).toList(),
					Instant.now()));
		}
	}
}
