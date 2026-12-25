package tn.esprit.artisans.notification.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.amqp.autoconfigure.RabbitListenerRetrySettingsCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chapitre 7 : communication asynchrone.
 *
 *  Commandes / Livraison --publient--> [exchange topic "ecommerce.events"]
 *        --(commande.*, livraison.*)--> [queue "notification.evenements"] --> Notifications
 *  Format du groupe : [commandes.events], [livraisons.events], [commun.events]
 *        --(commande.payee, livraison.terminee, suggestion.prete...)--> [queue "notification.groupe"]
 *  Message en échec après 3 tentatives --> [notification.evenements.dlx] --> [notification.evenements.dlq]
 *
 * Toutes les déclarations sont durables : un message publié pendant que
 * Notifications est arrêté reste dans la file et sera traité au redémarrage.
 */
@Configuration
public class RabbitMQConfig {

    @Bean
    public Declarables topologieNotifications(NotificationRabbitProperties props) {
        TopicExchange evenements = new TopicExchange(props.exchange(), true, false);
        DirectExchange dlx = new DirectExchange(props.deadLetterExchange(), true, false);

        Queue file = QueueBuilder.durable(props.queue())
                .deadLetterExchange(props.deadLetterExchange())
                .deadLetterRoutingKey(props.deadLetterQueue())
                .build();
        Queue fileErreurs = QueueBuilder.durable(props.deadLetterQueue()).build();

        List<Declarable> declarations = new ArrayList<>(List.of(evenements, dlx, file, fileErreurs,
                BindingBuilder.bind(fileErreurs).to(dlx).with(props.deadLetterQueue())));
        for (String cle : props.routingKeys()) {
            Binding binding = BindingBuilder.bind(file).to(evenements).with(cle);
            declarations.add(binding);
        }

        // Un exchange par service émetteur (topic, durable), comme dans la fiche du groupe
        Queue fileGroupe = QueueBuilder.durable(props.queueGroupe())
                .deadLetterExchange(props.deadLetterExchange())
                .deadLetterRoutingKey(props.deadLetterQueue())
                .build();
        declarations.add(fileGroupe);
        props.liaisonsGroupe().forEach((nom, cles) -> {
            TopicExchange exchange = new TopicExchange(nom, true, false);
            declarations.add(exchange);
            cles.forEach(cle -> declarations.add(BindingBuilder.bind(fileGroupe).to(exchange).with(cle)));
        });
        return new Declarables(declarations);
    }

    /**
     * Pas de nouvelle tentative pour un message définitivement invalide
     * (JSON illisible, événement incomplet) : réessayer ne changerait rien,
     * il part directement dans la file d'erreurs.
     * Les autres erreurs (ex. base indisponible) sont réessayées.
     */
    @Bean
    public RabbitListenerRetrySettingsCustomizer pasDeNouvelleTentativeSiMessageInvalide() {
        return settings -> settings.setExceptionPredicate(RabbitMQConfig::doitReessayer);
    }

    public static boolean doitReessayer(Throwable erreur) {
        for (Throwable t = erreur; t != null; t = t.getCause()) {
            if (t instanceof AmqpRejectAndDontRequeueException
                    || t instanceof MessageConversionException // JSON illisible (Spring AMQP)
                    || t instanceof org.springframework.messaging.converter.MessageConversionException) { // ex. texte brut
                return false;
            }
        }
        return true;
    }

    /**
     * Messages en JSON. Le type Java est déduit du paramètre du @RabbitListener
     * (et non d'un en-tête __TypeId__), car les producteurs n'ont pas nos classes.
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
