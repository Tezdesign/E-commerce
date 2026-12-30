package tn.esprit.artisans.notification.controller;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import tn.esprit.artisans.notification.config.NotificationRabbitProperties;
import tn.esprit.artisans.notification.entity.TypeNotification;
import tn.esprit.artisans.notification.event.EvenementGroupe;
import tn.esprit.artisans.notification.event.EvenementMetier;
import tn.esprit.artisans.notification.service.INotificationService;

/**
 * Outil de démonstration (rôle admin) : joue le rôle des services Commandes / Livraison
 * en publiant un événement métier, tant que ces services ne sont pas encore branchés.
 *
 * - RabbitMQ actif : l'événement est publié sur l'exchange, exactement comme le ferait
 *   un service producteur, puis consommé par EvenementListener (flux asynchrone réel).
 * - Mode autonome (sans RabbitMQ) : l'événement est traité directement par le service.
 */
@RestController
@RequestMapping("/api/simulation")
@Tag(name = "Simulation", description = "[admin] Publier un événement de test (démonstration)")
public class SimulationController {

    public record SimulationRequest(
            @NotNull(message = "Le type est obligatoire") TypeNotification type,
            @NotEmpty(message = "Au moins un destinataire") List<String> destinataireIds,
            Long commandeId,
            Map<String, String> donnees) {
    }

    public record SimulationResponse(String evenementId, String routingKey, String mode) {
    }

    private final RabbitTemplate rabbitTemplate;
    private final NotificationRabbitProperties props;
    private final INotificationService service;
    private final boolean rabbitActif;

    public SimulationController(RabbitTemplate rabbitTemplate, NotificationRabbitProperties props,
            INotificationService service,
            @Value("${spring.rabbitmq.listener.simple.auto-startup:true}") boolean rabbitActif) {
        this.rabbitTemplate = rabbitTemplate;
        this.props = props;
        this.service = service;
        this.rabbitActif = rabbitActif;
    }

    @PostMapping("/evenements")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "[admin] Publier un événement métier de test (202 : accepté, traitement asynchrone)")
    public SimulationResponse publier(@Valid @RequestBody SimulationRequest request) {
        EvenementMetier evenement = new EvenementMetier(
                "simulation-" + UUID.randomUUID(),
                request.type(),
                request.destinataireIds(),
                request.commandeId(),
                request.donnees() == null ? Map.of() : request.donnees(),
                Instant.now());
        String routingKey = routingKey(request.type());

        if (rabbitActif) {
            if (request.type() == TypeNotification.SUGGESTION_PRETE) {
                // Exactement ce que publiera le service intelligence
                evenement.destinataireIds().forEach(clientId -> rabbitTemplate.convertAndSend(
                        props.exchangeCommun(), routingKey, suggestion(evenement, clientId)));
            } else {
                rabbitTemplate.convertAndSend(props.exchange(), routingKey, evenement);
            }
            return new SimulationResponse(evenement.evenementId(), routingKey, "rabbitmq");
        }
        service.traiterEvenement(evenement);
        return new SimulationResponse(evenement.evenementId(), routingKey, "direct");
    }

    /** Format du groupe : un seul client, et la liste des produits (séparés par des virgules à la saisie). */
    private static EvenementGroupe suggestion(EvenementMetier e, String clientId) {
        List<EvenementGroupe.Produit> produits = Arrays.stream(e.donnees().getOrDefault("produits", "").split(","))
                .map(String::trim).filter(nom -> !nom.isEmpty())
                .map(nom -> new EvenementGroupe.Produit(null, nom)).toList();
        return new EvenementGroupe(e.evenementId(), null, clientId, null, null, produits, null, null, null, null);
    }

    /** COMMANDE_PAYEE -> commande.payee ; LIVRAISON_EN_COURS -> livraison.en_cours */
    static String routingKey(TypeNotification type) {
        String nom = type.name().toLowerCase(Locale.ROOT);
        int i = nom.indexOf('_');
        return nom.substring(0, i) + "." + nom.substring(i + 1);
    }
}
