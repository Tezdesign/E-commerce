package tn.esprit.commande.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

// name = nom du service dans Eureka : ni URL ni port en dur (I-1)
@FeignClient(name = "catalogue-service")
public interface CatalogueClient {

	@GetMapping("/produits/{id}")
	ProduitDto produit(@PathVariable("id") Long id);

	@PatchMapping("/produits/{id}/stock")
	void modifierStock(@PathVariable("id") Long id, @RequestBody OperationStock operation);

	record OperationStock(String operation, int quantite) {
	}
}
