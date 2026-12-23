package tn.esprit.catalogue.produit;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.catalogue.produit.ProduitDtos.*;

@RestController
@RequestMapping("/produits")
@Tag(name = "Produits", description = "Produits des artisans et stock")
public class ProduitController {

	private final ProduitService service;

	public ProduitController(ProduitService service) {
		this.service = service;
	}

	@Operation(summary = "Détail d'un produit avec son stock (appelé par Commandes, I-1)")
	@ApiResponse(responseCode = "200", description = "Produit")
	@ApiResponse(responseCode = "404", description = "Produit introuvable ou masqué")
	@GetMapping("/{id}")
	public ProduitReponse detail(@PathVariable Long id) {
		return service.detail(id);
	}

	@Operation(summary = "Créer un produit avec son stock initial")
	@ApiResponse(responseCode = "201", description = "Produit créé, en-tête Location")
	@ApiResponse(responseCode = "400", description = "Données invalides")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasRole('ARTISAN')")
	@PostMapping
	public ResponseEntity<ProduitReponse> creer(@Valid @RequestBody NouveauProduit demande, Authentication appelant) {
		ProduitReponse produit = service.creer(demande, appelant.getName());
		return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
				.path("/{id}").buildAndExpand(produit.id()).toUri()).body(produit);
	}

	@Operation(summary = "Modifier un produit, y compris son statut")
	@ApiResponse(responseCode = "200", description = "Produit modifié")
	@ApiResponse(responseCode = "403", description = "Produit d'un autre artisan")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasRole('ARTISAN')")
	@PutMapping("/{id}")
	public ProduitReponse modifier(@PathVariable Long id, @Valid @RequestBody ModificationProduit demande,
			Authentication appelant) {
		return service.modifier(id, demande, appelant);
	}

	@Operation(summary = "Retirer un produit (suppression logique : MASQUE)")
	@ApiResponse(responseCode = "204", description = "Produit masqué")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasAnyRole('ARTISAN','ADMIN')")
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void masquer(@PathVariable Long id, Authentication appelant) {
		service.masquer(id, appelant);
	}

	@Operation(summary = "Ajuster (artisan) ou réserver (service Commandes) du stock")
	@ApiResponse(responseCode = "200", description = "Nouveau stock")
	@ApiResponse(responseCode = "409", description = "Stock insuffisant")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasAnyRole('ARTISAN','SERVICE_COMMANDES')")
	@PatchMapping("/{id}/stock")
	public StockReponse stock(@PathVariable Long id, @Valid @RequestBody OperationStock demande, Authentication appelant) {
		return service.modifierStock(id, demande, appelant);
	}
}
