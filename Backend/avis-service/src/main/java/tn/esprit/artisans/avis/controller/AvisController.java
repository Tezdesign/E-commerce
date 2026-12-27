package tn.esprit.artisans.avis.controller;

import java.net.URI;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import tn.esprit.artisans.avis.dto.AvisModification;
import tn.esprit.artisans.avis.dto.AvisRequest;
import tn.esprit.artisans.avis.dto.AvisResponse;
import tn.esprit.artisans.avis.dto.Lecteur;
import tn.esprit.artisans.avis.dto.PageResponse;
import tn.esprit.artisans.avis.dto.SignalementRequest;
import tn.esprit.artisans.avis.dto.SignalementResponse;
import tn.esprit.artisans.avis.dto.StatutRequest;
import tn.esprit.artisans.avis.entity.Avis;
import tn.esprit.artisans.avis.entity.StatutAvis;
import tn.esprit.artisans.avis.service.IAvisService;
import tn.esprit.artisans.avis.service.TriAvis;

/**
 * API des avis. L'utilisateur est identifié par le "sub" de son jeton Keycloak :
 * il n'envoie jamais son identifiant lui-même, il ne peut donc pas publier au nom d'un autre.
 */
@RestController
@RequestMapping("/api/avis")
@Tag(name = "Avis", description = "Publier, consulter, signaler et modérer les avis")
public class AvisController {

    private final IAvisService service;
    private final AvisAssembleur assembleur;

    public AvisController(IAvisService service, AvisAssembleur assembleur) {
        this.service = service;
        this.assembleur = assembleur;
    }

    @PostMapping
    @Operation(summary = "[client] Publier un avis sur un produit reçu")
    @ApiResponse(responseCode = "201", description = "Avis publié")
    @ApiResponse(responseCode = "400", description = "Note hors de 1 à 5 ou commentaire vide")
    @ApiResponse(responseCode = "403", description = "Achat non vérifié")
    @ApiResponse(responseCode = "409", description = "Avis déjà donné sur ce produit")
    @ApiResponse(responseCode = "503", description = "Commandes indisponible, réessayer plus tard")
    public ResponseEntity<AvisResponse> publier(@Valid @RequestBody AvisRequest demande, Authentication auth) {
        Lecteur client = Lecteur.de(auth);
        Avis avis = service.publier(demande, client);
        return ResponseEntity.created(URI.create("/api/avis/" + avis.getId())).body(assembleur.un(avis, client));
    }

    @GetMapping
    @Operation(summary = "[public] Lister les avis publiés (filtres facultatifs, tri, pagination)")
    public PageResponse<AvisResponse> lister(
            @RequestParam(required = false) Long produitId,
            @RequestParam(required = false) String artisanId,
            @RequestParam(required = false) @Min(1) @Max(5) Integer note,
            @RequestParam(defaultValue = "RECENTS") TriAvis tri,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size,
            Authentication auth) {
        Page<Avis> avis = service.lister(produitId, artisanId, note, tri, page, size);
        return assembleur.page(avis, Lecteur.de(auth));
    }

    @GetMapping("/me")
    @Operation(summary = "[client] Mes avis, quel que soit leur statut")
    public PageResponse<AvisResponse> mesAvis(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size,
            Authentication auth) {
        Lecteur lecteur = Lecteur.de(auth);
        return assembleur.page(service.mesAvis(lecteur.id(), page, size), lecteur);
    }

    @GetMapping("/{id:\\d+}")
    @Operation(summary = "[public] Détail d'un avis (404 s'il est caché, sauf pour son auteur et l'administrateur)")
    public AvisResponse consulter(@PathVariable Long id, Authentication auth) {
        Lecteur lecteur = Lecteur.de(auth);
        return assembleur.un(service.consulter(id, lecteur), lecteur);
    }

    @PutMapping("/{id:\\d+}")
    @Operation(summary = "[client] Modifier son propre avis")
    public AvisResponse modifier(@PathVariable Long id, @Valid @RequestBody AvisModification demande,
                                 Authentication auth) {
        Lecteur client = Lecteur.de(auth);
        return assembleur.un(service.modifier(id, demande, client), client);
    }

    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "[client, admin] Supprimer un avis (le sien, ou n'importe lequel pour l'administrateur)")
    public void supprimer(@PathVariable Long id, Authentication auth) {
        service.supprimer(id, Lecteur.de(auth));
    }

    @PostMapping("/{id:\\d+}/signalements")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "[connecté] Signaler un avis inapproprié (une seule fois par utilisateur)")
    public SignalementResponse signaler(@PathVariable Long id, @Valid @RequestBody SignalementRequest demande,
                                        Authentication auth) {
        return SignalementResponse.from(service.signaler(id, demande, Lecteur.de(auth)));
    }

    // ---------------- Modération ----------------

    @GetMapping("/moderation")
    @Operation(summary = "[admin] Avis par statut (EN_MODERATION par défaut)")
    public PageResponse<AvisResponse> moderation(
            @RequestParam(defaultValue = "EN_MODERATION") StatutAvis statut,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size,
            Authentication auth) {
        return assembleur.page(service.parStatut(statut, page, size), Lecteur.de(auth));
    }

    @GetMapping("/{id:\\d+}/signalements")
    @Operation(summary = "[admin] Signalements d'un avis")
    public List<SignalementResponse> signalements(@PathVariable Long id) {
        return service.signalements(id).stream().map(SignalementResponse::from).toList();
    }

    @PatchMapping("/{id:\\d+}/statut")
    @Operation(summary = "[admin] Masquer (MASQUE) ou republier (PUBLIE) un avis")
    public AvisResponse moderer(@PathVariable Long id, @Valid @RequestBody StatutRequest demande,
                                Authentication auth) {
        return assembleur.un(service.moderer(id, demande.statut()), Lecteur.de(auth));
    }
}
