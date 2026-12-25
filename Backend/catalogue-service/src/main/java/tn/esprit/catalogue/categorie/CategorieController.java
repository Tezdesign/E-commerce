package tn.esprit.catalogue.categorie;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.catalogue.produit.ProduitService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/categories")
@Tag(name = "Catégories", description = "Gestion des catégories de produits")
public class CategorieController {

	private final CategorieRepository repository;

	private final ProduitService produits;

	public CategorieController(CategorieRepository repository, ProduitService produits) {
		this.produits = produits;
		this.repository = repository;
	}

	@Operation(summary = "Lister les catégories")
	@ApiResponse(responseCode = "200", description = "Liste des catégories")
	@GetMapping
	public List<Categorie> lister() {
		return repository.findAll();
	}

	@Operation(summary = "Créer une catégorie")
	@ApiResponse(responseCode = "201", description = "Catégorie créée")
	@ApiResponse(responseCode = "400", description = "Données invalides")
	@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide")
	@ApiResponse(responseCode = "403", description = "Réservé au rôle ADMIN")
	@ApiResponse(responseCode = "409", description = "Une catégorie porte déjà ce nom")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasRole('ADMIN')")
	@PostMapping
	public ResponseEntity<Categorie> creer(@Valid @RequestBody Categorie categorie) {
		try {
			Categorie saved = repository.saveAndFlush(categorie);
			return ResponseEntity.created(URI.create("/categories/" + saved.getId())).body(saved);
		} catch (DataIntegrityViolationException e) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Une catégorie porte déjà ce nom");
		}
	}

	@Operation(summary = "Détail d'une catégorie")
	@ApiResponse(responseCode = "200", description = "Catégorie")
	@ApiResponse(responseCode = "404", description = "Catégorie introuvable")
	@GetMapping("/{id}")
	public Categorie detail(@PathVariable Long id) {
		return repository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Catégorie introuvable"));
	}

	@Operation(summary = "Modifier une catégorie")
	@ApiResponse(responseCode = "200", description = "Catégorie modifiée")
	@ApiResponse(responseCode = "400", description = "Données invalides")
	@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide")
	@ApiResponse(responseCode = "403", description = "Réservé au rôle ADMIN")
	@ApiResponse(responseCode = "404", description = "Catégorie introuvable")
	@ApiResponse(responseCode = "409", description = "Une catégorie porte déjà ce nom")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasRole('ADMIN')")
	@PutMapping("/{id}")
	@Transactional // le nouveau nom et les evenements sont enregistres ensemble
	public Categorie modifier(@PathVariable Long id, @Valid @RequestBody Categorie demande) {
		Categorie categorie = detail(id);
		boolean renommee = !categorie.getNom().equals(demande.getNom());
		categorie.setNom(demande.getNom());
		categorie.setDescription(demande.getDescription());
		try {
			Categorie enregistree = repository.saveAndFlush(categorie);
			if (renommee) {
				produits.annoncerCategorie(id);
			}
			return enregistree;
		} catch (DataIntegrityViolationException e) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Une catégorie porte déjà ce nom");
		}
	}

	@Operation(summary = "Supprimer une catégorie vide")
	@ApiResponse(responseCode = "204", description = "Catégorie supprimée")
	@ApiResponse(responseCode = "401", description = "Jeton absent ou invalide")
	@ApiResponse(responseCode = "403", description = "Réservé au rôle ADMIN")
	@ApiResponse(responseCode = "404", description = "Catégorie introuvable")
	@ApiResponse(responseCode = "409", description = "Des produits utilisent cette catégorie")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasRole('ADMIN')")
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void supprimer(@PathVariable Long id) {
		Categorie categorie = detail(id);
		try {
			repository.delete(categorie); // la cle etrangere refuse si des produits l'utilisent, meme masques
		} catch (DataIntegrityViolationException e) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Des produits utilisent cette catégorie");
		}
	}
}
