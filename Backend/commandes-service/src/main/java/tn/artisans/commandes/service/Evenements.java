package tn.artisans.commandes.service;

import tn.artisans.commandes.model.*;
import tn.artisans.commandes.repository.CommandeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.*;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.*;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Slf4j @Component @RequiredArgsConstructor
public class Evenements {
    private static final String ECHANGE = "commandes.events";
    private static final String ECHANGE_LIVRAISONS = "livraisons.events";
    private static final String FILE = "commandes.livraison-terminee";
    private static final String FILE_COLLECTE = "commandes.colis-collecte";
    private final RabbitTemplate rabbit;
    private final CommandeRepository commandes;

    public record Ligne(Long produitId, int quantite, BigDecimal prixUnitaire) {}
    public record Evenement(String eventId, String occurredAt, Long commandeId, String clientId,
                            BigDecimal montant, String adresseLivraison, List<Ligne> lignes,
                            String destinataireNom, String destinataireTelephone,
                            String adresseCollecte) {}

    public void publier(String cle, Commande c) {
        var lignes = c.getLignes().stream()
            .map(l -> new Ligne(l.getProduitId(), l.getQuantite(), l.getPrixUnitaire()))
            .toList();
        var evenement = new Evenement(UUID.randomUUID().toString(), Instant.now().toString(),
            c.getId(), c.getClientId(), c.getMontantTotal(), c.getAdresseLivraison(), lignes,
            c.getDestinataireNom(), c.getDestinataireTelephone(), c.getAdresseCollecte());
        try {
            rabbit.convertAndSend(ECHANGE, cle, evenement);
        } catch (AmqpException e) {
            log.error("Événement {} non publié pour la commande {}", cle, c.getId(), e);
        }
    }

    @RabbitListener(queues = FILE)
    public void livraisonTerminee(Map<String, Object> message) {
        Long id = ((Number) message.get("commandeId")).longValue();
        commandes.findById(id).filter(c -> c.getStatut() == StatutCommande.PAYEE).ifPresent(c -> {
            c.setStatut(StatutCommande.LIVREE);
            commandes.save(c);
        });
    }

    @RabbitListener(queues = FILE_COLLECTE)
    public void colisCollecte(Map<String, Object> message) {
        Long id = ((Number) message.get("commandeId")).longValue();
        commandes.findById(id).ifPresent(c -> {
            if (c.getStatut() == StatutCommande.ANNULEE)
                log.warn("Colis collecté pour la commande {} déjà annulée", id);
            c.setColisCollecte(true);
            commandes.save(c);
        });
    }

    @Bean static Queue fileCollecte() { return new Queue(FILE_COLLECTE, true); }
    @Bean static Binding liaisonCollecte() {
        return BindingBuilder.bind(fileCollecte()).to(echangeLivraisons()).with("livraison.collectee");
    }
    @Bean static TopicExchange echangeCommandes() { return new TopicExchange(ECHANGE); }
    @Bean static TopicExchange echangeLivraisons() { return new TopicExchange(ECHANGE_LIVRAISONS); }
    @Bean static Queue fileLivraison() { return new Queue(FILE, true); }
    @Bean static Binding liaisonLivraison() {
        return BindingBuilder.bind(fileLivraison()).to(echangeLivraisons()).with("livraison.terminee");
    }
    @Bean static MessageConverter convertisseur() { return new Jackson2JsonMessageConverter(); }
}
