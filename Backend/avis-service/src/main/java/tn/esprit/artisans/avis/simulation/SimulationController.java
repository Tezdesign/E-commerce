package tn.esprit.artisans.avis.simulation;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tn.esprit.artisans.avis.config.RabbitMQConfig;
import tn.esprit.artisans.avis.entity.EvenementSortant;
import tn.esprit.artisans.avis.event.ProduitEvenement;
import tn.esprit.artisans.avis.repository.EvenementSortantRepository;
import tn.esprit.artisans.avis.service.IProduitService;

/**
 * Outil de démonstration (rôle ADMIN) : joue le rôle de Commandes et de Catalogue tant que ces services
 * ne sont pas branchés. Absent dès que app.commandes.simulation=false.
 */
@RestController
@RequestMapping("/api/simulation")
@ConditionalOnProperty(name = "app.commandes.simulation", havingValue = "true")
@Tag(name = "Simulation", description = "[admin] Jouer le rôle de Commandes et de Catalogue (démonstration)")
public class SimulationController {

    public record AchatRequest(@NotBlank(message = "Le client est obligatoire") String clientId,
                               @NotNull(message = "Le produit est obligatoire") Long produitId) {
    }

    public record PanneRequest(@NotNull(message = "true ou false") Boolean active) {
    }

    /** @param retire true : le produit est supprimé du catalogue */
    public record ProduitRequest(@NotNull(message = "Le produit est obligatoire") Long produitId,
                                 @Size(max = 200) String nom, String artisanId, boolean retire) {
    }

    public record Evenement(String cle, String contenu, LocalDateTime creeLe, boolean publie) {
        static Evenement from(EvenementSortant e) {
            return new Evenement(e.getCle(), e.getContenu(), e.getCreeLe(), e.getPublieLe() != null);
        }
    }

    public record Etat(boolean commandesEnPanne, boolean rabbitActif, List<CommandesSimulees.Achat> achats,
                       List<Evenement> evenements) {
    }

    private final CommandesSimulees commandes;
    private final IProduitService produitService;
    private final EvenementSortantRepository evenementRepository;
    private final RabbitTemplate rabbitTemplate;
    private final boolean rabbitActif;

    public SimulationController(CommandesSimulees commandes, IProduitService produitService,
                                EvenementSortantRepository evenementRepository, RabbitTemplate rabbitTemplate,
                                @Value("${app.rabbitmq.actif:false}") boolean rabbitActif) {
        this.commandes = commandes;
        this.produitService = produitService;
        this.evenementRepository = evenementRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.rabbitActif = rabbitActif;
    }

    @GetMapping
    @Operation(summary = "[admin] État de la simulation et 10 derniers événements d'Avis")
    public Etat etat() {
        return new Etat(commandes.estEnPanne(), rabbitActif, commandes.achats(),
                evenementRepository.findTop10ByOrderByIdDesc().stream().map(Evenement::from).toList());
    }

    @PostMapping("/achats")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "[admin] Simuler une commande livrée : le client pourra donner son avis")
    public CommandesSimulees.Achat livrer(@Valid @RequestBody AchatRequest demande) {
        return commandes.livrer(demande.clientId().strip(), demande.produitId());
    }

    @PutMapping("/panne")
    @Operation(summary = "[admin] Simuler une panne de Commandes (publier un avis répond alors 503)")
    public PanneRequest panne(@Valid @RequestBody PanneRequest demande) {
        commandes.setEnPanne(demande.active());
        return demande;
    }

    /** RabbitMQ actif : passe réellement par le broker, comme Catalogue. Sinon, appel direct du service. */
    @PostMapping("/produits")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "[admin] Simuler un événement du Catalogue : produit.modifie ou produit.supprime")
    public void produit(@Valid @RequestBody ProduitRequest p) {
        String cle = p.retire() ? "produit.supprime" : "produit.modifie";
        ProduitEvenement evenement = new ProduitEvenement(UUID.randomUUID().toString(), Instant.now(),
                p.produitId(), p.nom(), p.artisanId(), "ACTIF");
        if (rabbitActif) {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_CATALOGUE, cle, evenement);
        } else {
            produitService.appliquer(cle, evenement);
        }
    }
}
