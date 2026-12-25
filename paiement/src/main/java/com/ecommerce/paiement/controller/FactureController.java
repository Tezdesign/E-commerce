package com.ecommerce.paiement.controller;

import com.ecommerce.paiement.dto.FactureResponse;
import com.ecommerce.paiement.service.FactureService;
import com.ecommerce.paiement.security.UtilisateurCourant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/factures")
@Tag(name = "Factures", description = "Consulter et telecharger les factures")
public class FactureController {

    private final FactureService factureService;
    private final UtilisateurCourant utilisateur;

    public FactureController(FactureService factureService, UtilisateurCourant utilisateur) {
        this.factureService = factureService;
        this.utilisateur = utilisateur;
    }

    @GetMapping
    @Operation(summary = "Lister les factures d'un client",
            description = "ADMIN : toutes les factures, ou celles du clientId demande. CLIENT : uniquement les siennes (lu dans le jeton).")
    @ApiResponse(responseCode = "200", description = "Liste des factures, les plus recentes d'abord")
    public List<FactureResponse> lister(
            @Parameter(description = "Identifiant du client", example = "CLI-001")
            @RequestParam(required = false) String clientId) {
        return factureService.lister(utilisateur.filtreClient(clientId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detail d'une facture")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Facture trouvee"),
            @ApiResponse(responseCode = "404", description = "Facture introuvable",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public FactureResponse detail(@PathVariable Long id) {
        FactureResponse f = factureService.detail(id);
        utilisateur.verifierClient(f.clientId());
        return f;
    }

    @GetMapping(value = "/{id}/pdf", produces = {MediaType.APPLICATION_PDF_VALUE, MediaType.APPLICATION_PROBLEM_JSON_VALUE})
    @Operation(summary = "Telecharger la facture en PDF")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Fichier PDF",
                    content = @Content(mediaType = "application/pdf")),
            @ApiResponse(responseCode = "404", description = "Facture introuvable",
                    content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        utilisateur.verifierClient(factureService.detail(id).clientId());
        byte[] contenu = factureService.pdf(id);
        String nomFichier = factureService.numero(id) + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nomFichier).build().toString())
                .body(contenu);
    }
}
