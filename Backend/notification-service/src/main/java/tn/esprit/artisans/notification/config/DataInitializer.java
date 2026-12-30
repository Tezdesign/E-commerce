package tn.esprit.artisans.notification.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import tn.esprit.artisans.notification.entity.ModeleMessage;
import tn.esprit.artisans.notification.entity.TypeNotification;
import tn.esprit.artisans.notification.repository.ModeleMessageRepository;

/**
 * Crée les modèles de messages par défaut au démarrage, s'ils n'existent pas encore.
 *
 * SmartInitializingSingleton (et non CommandLineRunner) : les modèles sont créés AVANT
 * le démarrage du consommateur RabbitMQ. Sinon, des messages déjà en attente dans la file
 * seraient traités sans modèle et passeraient en ECHEC.
 */
@Component
public class DataInitializer implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final ModeleMessageRepository repository;

    public DataInitializer(ModeleMessageRepository repository) {
        this.repository = repository;
    }

    @Override
    public void afterSingletonsInstantiated() {
        List<ModeleMessage> defauts = List.of(
                new ModeleMessage(TypeNotification.COMMANDE_PAYEE, "Paiement confirmé",
                        "Votre commande {{numeroCommande}} est payée. Merci pour votre achat !"),
                new ModeleMessage(TypeNotification.COMMANDE_A_PREPARER, "Nouvelle commande",
                        "La commande {{numeroCommande}} est payée : vous pouvez préparer le colis."),
                new ModeleMessage(TypeNotification.COMMANDE_ANNULEE, "Commande annulée",
                        "Votre commande {{numeroCommande}} a été annulée."),
                new ModeleMessage(TypeNotification.LIVRAISON_AFFECTEE, "Livraison planifiée",
                        "Votre commande n°{{commandeId}} a été confiée à un livreur. Code de suivi : {{codeSuivi}}."),
                new ModeleMessage(TypeNotification.LIVRAISON_COLLECTEE, "Colis récupéré",
                        "Le livreur a récupéré votre colis {{codeSuivi}} chez l'artisan."),
                new ModeleMessage(TypeNotification.LIVRAISON_EN_COURS, "Colis en route",
                        "Votre colis {{codeSuivi}} est en cours de livraison."),
                new ModeleMessage(TypeNotification.LIVRAISON_LIVREE, "Colis livré",
                        "Votre colis {{codeSuivi}} a été livré. Vous pouvez laisser un avis sur vos produits."),
                new ModeleMessage(TypeNotification.LIVRAISON_ECHEC, "Livraison échouée",
                        "La livraison du colis {{codeSuivi}} a échoué. Le service client va vous contacter."),
                new ModeleMessage(TypeNotification.LIVRAISON_ANNULEE, "Livraison annulée",
                        "La livraison du colis {{codeSuivi}} a été annulée."),
                new ModeleMessage(TypeNotification.LIVREUR_COLIS_AFFECTE, "Nouveau colis",
                        "Un colis vous est affecté : {{codeSuivi}} (commande n°{{commandeId}})."),
                new ModeleMessage(TypeNotification.LIVREUR_COLIS_ANNULE, "Colis annulé",
                        "Ne passez pas chercher le colis {{codeSuivi}} : la livraison de la commande n°{{commandeId}} est annulée."),
                new ModeleMessage(TypeNotification.SUGGESTION_PRETE, "Des idées pour vous",
                        "Ces produits pourraient vous plaire : {{produits}}."),
                new ModeleMessage(TypeNotification.STOCK_BAS, "Stock bas",
                        "Il ne reste que {{quantiteDisponible}} unité(s) du produit n°{{produitId}}."),
                new ModeleMessage(TypeNotification.PRODUIT_RETIRE, "Produit retiré",
                        "L'administrateur a retiré votre produit « {{produit}} » de la boutique. "
                                + "Vous pouvez le remettre en vente depuis « Mes produits »."));

        int crees = 0;
        for (ModeleMessage modele : defauts) {
            if (!repository.existsByCode(modele.getCode())) {
                repository.save(modele);
                crees++;
            }
        }
        if (crees > 0) {
            log.info("{} modèle(s) de message créé(s) par défaut", crees);
        }
    }
}
