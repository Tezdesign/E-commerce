package com.ecommerce.paiement.controller;

import com.ecommerce.paiement.dto.*;
import com.ecommerce.paiement.entity.StatutTransaction;
import com.ecommerce.paiement.service.PaiementService;
import com.ecommerce.paiement.service.RemboursementService;
import com.ecommerce.paiement.service.ResultatEncaissement;
import com.ecommerce.paiement.security.UtilisateurCourant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/paiements")
@Tag(name = "Paiements", description = "Encaisser, consulter, rembourser et confirmer les paiements")
public class PaiementController {

    private final PaiementService paiementService;
    private final RemboursementService remboursementService;
    private final UtilisateurCourant utilisateur;

    public PaiementController(PaiementService paiementService, RemboursementService remboursementService,
                              UtilisateurCourant utilisateur) {
        this.paiementService = paiementService;
        this.remboursementService = remboursementService;
        this.utilisateur = utilisateur;
    }

    @PostMapping
    @Operation(summary = "Initier un paiement",
            description = "Cree une transaction et appelle la passerelle simulee. Les champs statut, devise "
                    + "(TND par defaut), referenceExterne et dateCreation sont fixes par le serveur. "
                    + "Renvoyer la meme requete avec la meme Idempotency-Key renvoie la transaction existante "
                    + "(200) sans nouveau debit.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Transaction creee ; en-tete Location = son URI"),
            @ApiResponse(responseCode = "200", description = "Meme cle d'idempotence deja traitee : transaction existante"),
            @ApiResponse(responseCode = "400", description = "Corps invalide, JSON mal forme ou Idempotency-Key absente",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Jeton absent ou invalide",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Un CLIENT paie pour un autre client, ou commande d'un autre client",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Commande deja payee ou cle d'idempotence reutilisee avec un autre contenu",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<TransactionResponse> initier(
            @Parameter(description = "Identifiant unique de la tentative de paiement", example = "7f3c2a10-0001", required = true)
            @RequestHeader("Idempotency-Key") String cleIdempotence,
            @Valid @RequestBody PaiementRequest requete) {
        // Un CLIENT ne paie que pour lui-meme (clientId du jeton) ; un ADMIN peut payer pour un client
        utilisateur.verifierClient(requete.clientId());
        ResultatEncaissement resultat = paiementService.encaisser(requete, cleIdempotence);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(resultat.transaction().id()).toUri();
        HttpStatus statut = resultat.cree() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(statut).location(location).body(resultat.transaction());
    }

    @GetMapping
    @Operation(summary = "Lister les paiements", description = "Pagination et filtres facultatifs commandeId, clientId, statut")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page de transactions, les plus recentes d'abord"),
            @ApiResponse(responseCode = "400", description = "Parametre invalide (statut inconnu, page ou size hors limites)",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public PageResponse<TransactionResponse> lister(
            @RequestParam(required = false) String commandeId,
            @RequestParam(required = false) String clientId,
            @RequestParam(required = false) StatutTransaction statut,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        // Un CLIENT ne voit que ses paiements, quel que soit le filtre demande
        return paiementService.lister(commandeId, utilisateur.filtreClient(clientId), statut, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detail d'une transaction")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transaction trouvee"),
            @ApiResponse(responseCode = "400", description = "Identifiant non numerique",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Transaction introuvable",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public TransactionResponse detail(@PathVariable Long id) {
        TransactionResponse t = paiementService.detail(id);
        utilisateur.verifierClient(t.clientId());
        return t;
    }

    @PostMapping("/{id}/remboursements")
    @Operation(summary = "Rembourser tout ou partie d'un paiement",
            description = "Le cumul rembourse ne peut pas depasser le montant paye. Statut final : "
                    + "REMBOURSEE_PARTIELLEMENT ou REMBOURSEE.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Remboursement cree ; en-tete Location = son URI"),
            @ApiResponse(responseCode = "400", description = "Corps invalide",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Transaction introuvable",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Paiement non reussi ou montant superieur au restant",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RemboursementResponse> rembourser(@PathVariable Long id,
                                                            @Valid @RequestBody RemboursementRequest requete) {
        RemboursementResponse r = remboursementService.rembourser(id, requete);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{rid}").buildAndExpand(r.id()).toUri();
        return ResponseEntity.created(location).body(r);
    }

    @GetMapping("/{id}/remboursements")
    @Operation(summary = "Lister les remboursements d'un paiement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des remboursements"),
            @ApiResponse(responseCode = "404", description = "Transaction introuvable",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public List<RemboursementResponse> listerRemboursements(@PathVariable Long id) {
        utilisateur.verifierClient(paiementService.detail(id).clientId());
        return remboursementService.lister(id);
    }

    @GetMapping("/{id}/remboursements/{remboursementId}")
    @Operation(summary = "Detail d'un remboursement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Remboursement trouve"),
            @ApiResponse(responseCode = "404", description = "Remboursement introuvable pour cette transaction",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public RemboursementResponse detailRemboursement(@PathVariable Long id, @PathVariable Long remboursementId) {
        utilisateur.verifierClient(paiementService.detail(id).clientId());
        return remboursementService.detail(id, remboursementId);
    }

    @PostMapping("/webhook")
    @Operation(summary = "Recevoir la confirmation de la passerelle simulee",
            description = "Fixe le statut definitif d'une transaction EN_ATTENTE (ex. VIREMENT). "
                    + "Un webhook recu deux fois est sans effet.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notification traitee ; etat actuel de la transaction"),
            @ApiResponse(responseCode = "400", description = "Corps invalide ou resultat non definitif",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Reference externe inconnue",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public TransactionResponse webhook(@Valid @RequestBody WebhookRequest requete) {
        return paiementService.traiterWebhook(requete);
    }
}
