package tn.esprit.commun.messaging;

import org.bson.types.Decimal128;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import tn.esprit.commun.modele.ProduitIndexe;
import tn.esprit.commun.modele.Vente;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

// Chaque evenement n'ecrit que ses propres champs : doublons et desordre ne changent rien.
@Component
public class Ecouteurs {

	public record Produit(Instant occurredAt, Long produitId, String nom, String description, BigDecimal prix,
			Long categorieId, String categorieNom, String artisanId, String statut, List<String> images) {
	}

	public record Commande(Instant occurredAt, Long commandeId, String clientId, List<Vente.Ligne> lignes) {
	}

	public record Paiement(Long commandeId, BigDecimal montant) {
	}

	public record Livraison(Instant occurredAt, Long commandeId) {
	}

	public record Avis(Instant occurredAt, Long produitId, Double moyenne, Integer nombreAvis) {
	}

	private final MongoTemplate mongo;

	Ecouteurs(MongoTemplate mongo) {
		this.mongo = mongo;
	}

	// I-7
	@RabbitListener(queues = RabbitMQConfig.PRODUITS)
	public void produit(@Payload Produit e, @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String cle) {
		Objects.requireNonNull(e.produitId(), "produitId manquant");
		Update maj = new Update();
		if ("produit.supprime".equals(cle)) {
			maj.set("statut", "MASQUE");
		} else {
			maj.set("nom", e.nom()).set("description", e.description())
					.set("prix", e.prix() == null ? null : new Decimal128(e.prix()))
					.set("categorieId", e.categorieId()).set("categorieNom", e.categorieNom())
					.set("artisanId", e.artisanId()).set("statut", e.statut()).set("images", e.images());
		}
		siPlusRecent(e.produitId(), "dernierEvenementAt", e.occurredAt(), maj);
	}

	// I-11
	@RabbitListener(queues = RabbitMQConfig.AVIS)
	public void avis(Avis e) {
		Objects.requireNonNull(e.produitId(), "produitId manquant");
		siPlusRecent(e.produitId(), "dernierAvisAt", e.occurredAt(),
				new Update().set("noteMoyenne", e.moyenne()).set("nombreAvis", e.nombreAvis()));
	}

	// I-4 et I-8
	@RabbitListener(queues = RabbitMQConfig.COMMANDES)
	public void commande(@Payload Commande e, @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String cle) {
		if ("commande.annulee".equals(cle)) {
			vente(e.commandeId(), new Update().set("annulee", true));
			return;
		}
		Objects.requireNonNull(e.clientId(), "clientId manquant");
		Objects.requireNonNull(e.occurredAt(), "occurredAt manquant");
		if (e.lignes() == null || e.lignes().stream()
				.anyMatch(l -> l.produitId() == null || l.prixUnitaire() == null || l.quantite() <= 0)) {
			throw new IllegalArgumentException("lignes invalides : " + e);
		}
		vente(e.commandeId(), new Update().set("clientId", e.clientId()).set("lignes", e.lignes())
				.set("payeeLe", e.occurredAt()));
	}

	// I-6
	@RabbitListener(queues = RabbitMQConfig.PAIEMENTS)
	public void paiement(Paiement e) {
		Objects.requireNonNull(e.montant(), "montant manquant");
		vente(e.commandeId(), new Update().set("montantConfirme", new Decimal128(e.montant())));
	}

	// I-5
	@RabbitListener(queues = RabbitMQConfig.LIVRAISONS)
	public void livraison(Livraison e) {
		Objects.requireNonNull(e.occurredAt(), "occurredAt manquant");
		vente(e.commandeId(), new Update().set("livreeLe", e.occurredAt()));
	}

	private void vente(Long commandeId, Update maj) {
		Objects.requireNonNull(commandeId, "commandeId manquant");
		mongo.upsert(query(where("_id").is(commandeId)), maj, Vente.class);
	}

	// ignore un evenement plus ancien que le dernier traite
	private void siPlusRecent(Long produitId, String champDate, Instant date, Update maj) {
		Objects.requireNonNull(date, "occurredAt manquant");
		Query requete = query(where("_id").is(produitId).and(champDate).not().gt(date));
		maj.set(champDate, date);
		try {
			mongo.upsert(requete, maj, ProduitIndexe.class);
		} catch (DuplicateKeyException premier) {
			// le document existe : soit il est plus recent, soit une autre file vient de le creer
			try {
				mongo.upsert(requete, maj, ProduitIndexe.class);
			} catch (DuplicateKeyException ancien) {
				// evenement perime : ignore
			}
		}
	}
}
