package tn.esprit.artisans.avis.event;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import tn.esprit.artisans.avis.config.RabbitMQConfig;
import tn.esprit.artisans.avis.exception.EvenementInvalideException;
import tn.esprit.artisans.avis.service.IProduitService;

/** Consommateur RabbitMQ : tient à jour la copie locale des produits. */
@Component
public class ProduitListener {

    private final IProduitService service;

    public ProduitListener(IProduitService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitMQConfig.FILE_PRODUITS)
    public void recevoir(ProduitEvenement evenement, @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String cle) {
        try {
            service.appliquer(cle, evenement);
        } catch (EvenementInvalideException e) {
            throw new AmqpRejectAndDontRequeueException(e.getMessage(), e); // file d'erreurs, sans nouvel essai
        }
    }
}
