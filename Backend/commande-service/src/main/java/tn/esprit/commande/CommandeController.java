package tn.esprit.commande;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.commande.client.CatalogueClient;
import tn.esprit.commande.client.CatalogueClient.OperationStock;
import tn.esprit.commande.client.ProduitDto;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/commandes")
public class CommandeController {

	public record NouvelleCommande(@NotNull Long produitId, @Min(1) int quantite) {
	}

	public record CommandeDetail(Commande commande, ProduitDto produit) {
	}

	private final CommandeRepository repository;
	private final CatalogueClient catalogue;

	public CommandeController(CommandeRepository repository, CatalogueClient catalogue) {
		this.repository = repository;
		this.catalogue = catalogue;
	}

	@PostMapping
	public ResponseEntity<Commande> commander(@Valid @RequestBody NouvelleCommande demande, Authentication client) {
		// 1. le produit doit exister (404) et donne le prix du jour
		ProduitDto produit = catalogue.produit(demande.produitId());
		// 2. verification + reservation en un seul appel atomique : stock insuffisant -> 409
		catalogue.modifierStock(demande.produitId(), new OperationStock("RESERVER", demande.quantite()));
		// ponytail: si l'enregistrement echoue ici, le stock reste reserve ; a liberer via CommandeAnnulee (I-8)
		Commande commande = repository.save(new Commande(client.getName(), demande.produitId(), demande.quantite(), produit.prix()));
		return ResponseEntity.created(URI.create("/commandes/" + commande.getId())).body(commande);
	}

	@GetMapping
	public List<Commande> mesCommandes(Authentication client) {
		return repository.findByClientId(client.getName());
	}

	@GetMapping("/{id}")
	public CommandeDetail detail(@PathVariable Long id, Authentication client) {
		Commande commande = repository.findById(id).filter(c -> c.getClientId().equals(client.getName()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande introuvable"));
		return new CommandeDetail(commande, catalogue.produit(commande.getProduitId()));
	}
}
