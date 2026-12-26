package com.ecommerce.paiement.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Files RabbitMQ du Paiement.
 * - paiementQueue : Paiement PUBLIE les evenements PaiementConfirme, PaiementRefuse, PaiementRembourse
 *   (consommee par Notifications). Declaree aussi ici pour que les messages attendent dans la file
 *   meme si Notifications n'est pas encore demarre.
 * - commandeAnnuleeQueue : Paiement CONSOMME les evenements CommandeAnnulee (publies par Commandes).
 * - paiements.events (echange topic) : Paiement PUBLIE PaiementConfirme en JSON, cle paiement.confirme,
 *   pour le service intelligence (I-6).
 * Les files et l'echange sont durables : leur definition survit au redemarrage du broker.
 */
@Configuration
public class RabbitMQConfig {

    public static final String PAIEMENT_QUEUE = "paiementQueue";
    public static final String COMMANDE_ANNULEE_QUEUE = "commandeAnnuleeQueue";

    /**
     * Service intelligence (I-6) : echange topic sur lequel Paiement publie ses evenements JSON.
     * Le service intelligence y lie sa propre file (service-commun.paiements) avec la cle paiement.confirme.
     */
    public static final String PAIEMENTS_EXCHANGE = "paiements.events";
    public static final String CLE_PAIEMENT_CONFIRME = "paiement.confirme";

    @Bean
    public Queue paiementQueue() {
        return new Queue(PAIEMENT_QUEUE, true);
    }

    @Bean
    public Queue commandeAnnuleeQueue() {
        return new Queue(COMMANDE_ANNULEE_QUEUE, true);
    }

    /** Commandes publie CommandeAnnulee sur son echange : la file de Paiement s'y abonne. */
    @Bean
    public TopicExchange commandesExchange() {
        return new TopicExchange("commandes.events", true, false);
    }

    @Bean
    public Binding liaisonCommandeAnnulee() {
        return BindingBuilder.bind(commandeAnnuleeQueue()).to(commandesExchange()).with("commande.annulee");
    }

    /** Virement confirme apres l'annulation de la commande : Commandes demande le remboursement. */
    @Bean
    public Binding liaisonRemboursementDemande() {
        return BindingBuilder.bind(commandeAnnuleeQueue()).to(commandesExchange()).with("remboursement.demande");
    }

    /** Echange topic durable, non supprime automatiquement. Le declarer aussi cote intelligence est sans risque. */
    @Bean
    public TopicExchange paiementsExchange() {
        return new TopicExchange(PAIEMENTS_EXCHANGE, true, false);
    }
}
