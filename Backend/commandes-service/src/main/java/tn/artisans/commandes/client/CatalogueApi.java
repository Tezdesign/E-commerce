package tn.artisans.commandes.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

// name = nom du service dans Eureka : ni URL ni port en dur (I-1)
@FeignClient(name = "catalogue-service", configuration = JetonServiceConfig.class)
public interface CatalogueApi {

    // Les champs utiles de la réponse : le reste du JSON est ignoré
    record ProduitDto(Long id, String nom, BigDecimal prix, int quantiteDisponible, String adresseAtelier) {}
    record OperationStock(String operation, int quantite) {}

    @GetMapping("/produits/{id}")
    ProduitDto produit(@PathVariable("id") Long id);

    @PatchMapping("/produits/{id}/stock")
    void modifierStock(@PathVariable("id") Long id, @RequestBody OperationStock operation);
}
