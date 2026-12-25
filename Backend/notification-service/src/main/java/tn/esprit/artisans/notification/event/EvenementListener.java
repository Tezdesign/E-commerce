package tn.esprit.artisans.notification.event;

import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import tn.esprit.artisans.notification.exception.EvenementInvalideException;
import tn.esprit.artisans.notification.service.INotificationService;

/**
 * Consommateur RabbitMQ : reçoit les événements métier et les transmet au service.
 *
 * Cas de panne :
 *  - événement invalide            -> rejeté sans nouvel essai, part en file d'erreurs (DLQ)
 *  - base indisponible / exception -> 3 tentatives (application.properties), puis DLQ
 *  - événement reçu deux fois      -> ignoré par le service (idempotence)
 */
@Component
public class EvenementListener {

    private static final Logger log = LoggerFactory.getLogger(EvenementListener.class);

    private final INotificationService service;

    private final EvenementGroupeAdapter adapter;

    public EvenementListener(INotificationService service, EvenementGroupeAdapter adapter) {
        this.service = service;
        this.adapter = adapter;
    }

    @RabbitListener(queues = "${app.rabbitmq.queue}")
    public void recevoir(EvenementMetier evenement) {
        log.info("Événement reçu : {} ({})", evenement.evenementId(), evenement.type());
        traiter(() -> evenement);
    }

    /** Format du groupe (eventId, clientId...) : le type est donné par la clé de routage. */
    @RabbitListener(queues = "${app.rabbitmq.queue-groupe}")
    public void recevoirGroupe(EvenementGroupe evenement,
                               @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String cle) {
        log.info("Événement du groupe reçu : {} ({})", evenement.eventId(), cle);
        traiter(() -> adapter.convertir(cle, evenement));
    }

    private void traiter(Supplier<EvenementMetier> evenement) {
        try {
            service.traiterEvenement(evenement.get());
        } catch (EvenementInvalideException e) {
            log.warn("Événement rejeté : {}", e.getMessage());
            throw new AmqpRejectAndDontRequeueException(e.getMessage(), e);
        }
    }
}
