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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/categories")
@Tag(name = "Catégories", description = "Gestion des catégories de produits")
public class CategorieController {

	private final CategorieRepository repository;

	public CategorieController(CategorieRepository repository) {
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
}
