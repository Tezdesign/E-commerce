package tn.esprit.catalogue.categorie;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import tn.esprit.catalogue.messaging.CatalogueProducer;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/categories")
@Tag(name = "Catégories", description = "Gestion des catégories de produits")
public class CategorieController {

	private final CategorieRepository repository;
	private final CatalogueProducer producer;

	public CategorieController(CategorieRepository repository, CatalogueProducer producer) {
		this.repository = repository;
		this.producer = producer;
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
	@ApiResponse(responseCode = "409", description = "Une catégorie porte déjà ce nom")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Categorie creer(@Valid @RequestBody Categorie categorie) {
		try {
			Categorie saved = repository.saveAndFlush(categorie);
			producer.envoyerNotification("Nouvelle catégorie disponible : " + saved.getNom());
			return saved;
		} catch (DataIntegrityViolationException e) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Une catégorie porte déjà ce nom");
		}
	}
}
