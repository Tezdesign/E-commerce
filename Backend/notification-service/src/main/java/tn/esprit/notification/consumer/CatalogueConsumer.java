package tn.esprit.notification.consumer;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import tn.esprit.notification.config.RabbitMQConfig;

// I-9 : version de demonstration, le traitement complet est celui de la fiche Notifications
@Service
public class CatalogueConsumer {

	public record StockBas(String eventId, Long produitId, String artisanId, int quantiteDisponible, int seuilAlerte) {
	}

	@RabbitListener(queues = RabbitMQConfig.STOCK_BAS_QUEUE)
	public void recevoirNotification(StockBas alerte) {
		System.out.println("===========================");
		System.out.println("    NOUVELLE NOTIFICATION   ");
		System.out.println("===========================");
		System.out.println("Stock bas pour le produit " + alerte.produitId() + " : " + alerte.quantiteDisponible()
				+ " restant(s), seuil " + alerte.seuilAlerte() + " (artisan " + alerte.artisanId() + ")");
		System.out.println("===========================");
	}
}
