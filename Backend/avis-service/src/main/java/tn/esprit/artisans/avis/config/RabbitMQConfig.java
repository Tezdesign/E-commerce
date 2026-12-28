package tn.esprit.artisans.avis.config;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.BindingBuilder;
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
 *  Avis --avis.publie--> [exchange topic "avis.events"] --> [queue "service-commun.avis"] --> service intelligence
 *  Catalogue --produit.*--> [exchange topic "catalogue.events"] --> [queue "avis.produits"] --> Avis
 *  Message en échec après 3 tentatives --> [avis.produits.dlx] --> [avis.produits.dlq]
 *
 * Tout est durable : un message publié pendant qu'un service est arrêté l'attend dans sa file.
 */
@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE_AVIS = "avis.events";
    public static final String CLE_AVIS_PUBLIE = "avis.publie";
    public static final String EXCHANGE_CATALOGUE = "catalogue.events";
    public static final String FILE_PRODUITS = "avis.produits";
    private static final String DLX = FILE_PRODUITS + ".dlx";
    private static final String DLQ = FILE_PRODUITS + ".dlq";
    /** Même nom et mêmes réglages que dans commun-service : les deux déclarations doivent être identiques. */
    private static final String FILE_SERVICE_COMMUN = "service-commun.avis";

    @Bean
    public Declarables topologieAvis() {
        TopicExchange avis = new TopicExchange(EXCHANGE_AVIS, true, false);
        TopicExchange catalogue = new TopicExchange(EXCHANGE_CATALOGUE, true, false);
        DirectExchange dlx = new DirectExchange(DLX, true, false);
        Queue produits = QueueBuilder.durable(FILE_PRODUITS)
                .deadLetterExchange(DLX).deadLetterRoutingKey(DLQ).build();
        Queue erreurs = QueueBuilder.durable(DLQ).build();
        // Déclarée dès maintenant : sinon les avis publiés avant le premier démarrage
        // du service intelligence seraient perdus.
        Queue serviceCommun = QueueBuilder.durable(FILE_SERVICE_COMMUN).build();
        return new Declarables(avis, catalogue, dlx, produits, erreurs, serviceCommun,
                BindingBuilder.bind(produits).to(catalogue).with("produit.*"),
                BindingBuilder.bind(erreurs).to(dlx).with(DLQ),
                BindingBuilder.bind(serviceCommun).to(avis).with(CLE_AVIS_PUBLIE));
    }

    /** Un message définitivement invalide part directement en file d'erreurs ; les autres erreurs sont réessayées. */
    @Bean
    public RabbitListenerRetrySettingsCustomizer pasDeNouvelleTentativeSiMessageInvalide() {
        return settings -> settings.setExceptionPredicate(RabbitMQConfig::doitReessayer);
    }

    public static boolean doitReessayer(Throwable erreur) {
        for (Throwable t = erreur; t != null; t = t.getCause()) {
            if (t instanceof AmqpRejectAndDontRequeueException
                    || t instanceof MessageConversionException
                    || t instanceof org.springframework.messaging.converter.MessageConversionException) {
                return false;
            }
        }
        return true;
    }

    /** JSON ; le type Java vient du paramètre du @RabbitListener car Catalogue n'a pas nos classes. */
    @Bean
    public MessageConverter jsonMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
