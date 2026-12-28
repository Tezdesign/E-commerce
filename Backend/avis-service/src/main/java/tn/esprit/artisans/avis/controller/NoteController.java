package tn.esprit.artisans.avis.controller;

import java.util.function.Function;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import tn.esprit.artisans.avis.dto.NoteArtisanResponse;
import tn.esprit.artisans.avis.dto.NoteProduitResponse;
import tn.esprit.artisans.avis.dto.NoteResponse;
import tn.esprit.artisans.avis.dto.PageResponse;
import tn.esprit.artisans.avis.service.INoteService;

/** Notes moyennes, en lecture publique. */
@RestController
@RequestMapping("/api")
@Tag(name = "Notes", description = "Note moyenne des produits et des artisans")
public class NoteController {

    private final INoteService service;

    public NoteController(INoteService service) {
        this.service = service;
    }

    @GetMapping("/produits/{produitId:\\d+}/note")
    @Operation(summary = "[public] Note moyenne, nombre d'avis et répartition d'un produit")
    public NoteResponse noteProduit(@PathVariable Long produitId) {
        return service.noteProduit(produitId);
    }

    @GetMapping("/produits/notes")
    @Operation(summary = "[public] Produits et leur note (filtre facultatif artisanId)")
    public PageResponse<NoteProduitResponse> notesDesProduits(
            @RequestParam(required = false) String artisanId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return PageResponse.from(service.notesDesProduits(artisanId, page, size), Function.identity());
    }

    @GetMapping("/artisans/{artisanId}/note")
    @Operation(summary = "[public] Réputation d'un artisan : moyenne des avis sur ses produits")
    public NoteArtisanResponse noteArtisan(@PathVariable String artisanId) {
        return service.noteArtisan(artisanId);
    }
}
