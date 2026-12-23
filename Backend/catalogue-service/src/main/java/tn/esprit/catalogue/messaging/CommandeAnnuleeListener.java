package tn.esprit.catalogue.messaging;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.catalogue.messaging.Evenements.CommandeAnnulee;
import tn.esprit.catalogue.produit.ProduitService;

// I-8 : une commande annulee libere le stock reserve
@Component
public class CommandeAnnuleeListener {

	private final ProduitService service;

	public CommandeAnnuleeListener(ProduitService service) {
		this.service = service;
	}

	@RabbitListener(queues = RabbitMQConfig.ANNULATION_QUEUE)
	public void recevoir(CommandeAnnulee evenement) {
		if (evenement.lignes() == null || evenement.lignes().stream()
				.anyMatch(l -> l.produitId() == null || l.quantite() <= 0)) {
			throw new AmqpRejectAndDontRequeueException("CommandeAnnulee invalide : " + evenement);
		}
		service.libererStock(evenement);
	}
}
