package tn.esprit.commun.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.commun.modele.Consultation;
import tn.esprit.commun.modele.ProduitIndexe;
import tn.esprit.commun.recommandation.Recommandations;

import java.time.Instant;
import java.util.List;

@RestController
@Tag(name = "Recommandations")
public class ClientController {

	record NouvelleConsultation(@NotNull Long produitId) {
	}

	private final MongoTemplate mongo;
	private final Recommandations recommandations;

	ClientController(MongoTemplate mongo, Recommandations recommandations) {
		this.mongo = mongo;
		this.recommandations = recommandations;
	}

	@Operation(summary = "Enregistrer qu'un client a consulté un produit")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasRole('CLIENT')")
	@PostMapping("/consultations")
	@ResponseStatus(HttpStatus.CREATED)
	public void consulter(@Valid @RequestBody NouvelleConsultation demande, Authentication appelant) {
		ProduitIndexe produit = actif(demande.produitId());
		mongo.insert(new Consultation(null, appelant.getName(), produit.produitId(), produit.categorieId(), Instant.now()));
	}

	@Operation(summary = "Produits similaires à un produit")
	@GetMapping("/recommandations/produits/{produitId}")
	public List<ProduitResume> similaires(@PathVariable Long produitId) {
		return recommandations.similaires(actif(produitId)).stream().map(ProduitResume::de).toList();
	}

	@Operation(summary = "Produits suggérés au client connecté")
	@SecurityRequirement(name = "bearer")
	@PreAuthorize("hasRole('CLIENT')")
	@GetMapping("/recommandations/moi")
	public List<ProduitResume> pourMoi(Authentication appelant) {
		NomsController.retenir(mongo, appelant); // la boutique appelle cette route à chaque visite d'un client
		return recommandations.pour(appelant.getName()).stream().map(ProduitResume::de).toList();
	}

	private ProduitIndexe actif(Long id) {
		ProduitIndexe produit = mongo.findById(id, ProduitIndexe.class);
		if (produit == null || !"ACTIF".equals(produit.statut())) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Produit introuvable");
		}
		return produit;
	}
}
