package tn.esprit.commun.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

	public static final String EXCHANGE = "commun.events";
	static final String PRODUITS = "service-commun.produits";
	static final String COMMANDES = "service-commun.commandes";
	static final String PAIEMENTS = "service-commun.paiements";
	static final String LIVRAISONS = "service-commun.livraisons";
	static final String AVIS = "service-commun.avis";
	private static final String ERREURS = "service-commun.erreurs";

	// une file durable par emetteur, liee a son echange.
	// Sans argument : le Catalogue declare deja service-commun.produits, les declarations doivent etre identiques
	@Bean
	Declarables files() {
		Declarables d = new Declarables(new TopicExchange(EXCHANGE), new Queue(ERREURS));
		ecouter(d, PRODUITS, "catalogue.events", "produit.*");
		ecouter(d, COMMANDES, "commandes.events", "commande.payee", "commande.annulee");
		ecouter(d, PAIEMENTS, "paiements.events", "paiement.confirme");
		ecouter(d, LIVRAISONS, "livraisons.events", "livraison.terminee");
		ecouter(d, AVIS, "avis.events", "avis.publie");
		return d;
	}

	private static void ecouter(Declarables d, String file, String echange, String... cles) {
		Queue queue = new Queue(file);
		TopicExchange exchange = new TopicExchange(echange);
		d.getDeclarables().add(queue);
		d.getDeclarables().add(exchange);
		for (String cle : cles) {
			d.getDeclarables().add(BindingBuilder.bind(queue).to(exchange).with(cle));
		}
	}

	// apres les essais, le message est garde dans la file d'erreurs avec la cause
	@Bean
	MessageRecoverer fileErreurs(RabbitTemplate rabbit) {
		return new RepublishMessageRecoverer(rabbit, "", ERREURS);
	}

	@Bean
	MessageConverter jsonMessageConverter(ObjectMapper mapper) {
		return new Jackson2JsonMessageConverter(mapper);
	}
}
