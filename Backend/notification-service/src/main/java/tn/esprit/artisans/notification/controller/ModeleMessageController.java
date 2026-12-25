package tn.esprit.artisans.notification.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import tn.esprit.artisans.notification.dto.ModeleRequest;
import tn.esprit.artisans.notification.dto.ModeleResponse;
import tn.esprit.artisans.notification.entity.ModeleMessage;
import tn.esprit.artisans.notification.service.IModeleMessageService;

/** Gestion des modèles de messages (réservée à l'administrateur). */
@RestController
@RequestMapping("/api/modeles")
@Tag(name = "Modèles de messages", description = "Administration des modèles (rôle admin)")
public class ModeleMessageController {

    private final IModeleMessageService service;

    public ModeleMessageController(IModeleMessageService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les modèles")
    public List<ModeleResponse> lister() {
        return service.lister().stream().map(ModeleResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un modèle")
    public ModeleResponse consulter(@PathVariable Long id) {
        return ModeleResponse.from(service.consulter(id));
    }

    @PostMapping
    @Operation(summary = "Créer un modèle (201, 400, 409 si le code existe déjà)")
    public ResponseEntity<ModeleResponse> creer(@Valid @RequestBody ModeleRequest request) {
        ModeleMessage cree = service.creer(request);
        return ResponseEntity.created(URI.create("/api/modeles/" + cree.getId())).body(ModeleResponse.from(cree));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un modèle")
    public ModeleResponse modifier(@PathVariable Long id, @Valid @RequestBody ModeleRequest request) {
        return ModeleResponse.from(service.modifier(id, request));
    }

    @PatchMapping("/{id}/activation")
    @Operation(summary = "Activer ou désactiver un modèle (actif=true|false)")
    public ModeleResponse changerActivation(@PathVariable Long id, @RequestParam boolean actif) {
        return ModeleResponse.from(service.changerActivation(id, actif));
    }
}
