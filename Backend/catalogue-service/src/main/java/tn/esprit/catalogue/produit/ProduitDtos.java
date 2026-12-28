package tn.esprit.catalogue.produit;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ProduitDtos {

	private ProduitDtos() {
	}

	// pas d'artisanId ici : il vient du jeton
	public record NouveauProduit(
			@NotBlank @Size(max = 150) String nom,
			@Size(max = 2000) String description,
			@NotNull @Positive @Digits(integer = 7, fraction = 3) BigDecimal prix,
			@NotNull Long categorieId,
			List<String> images,
			@PositiveOrZero int quantiteInitiale,
			@PositiveOrZero int seuilAlerte,
			@Size(max = 255) String adresseAtelier) {
	}

	// remplacement complet ; le stock se modifie avec PATCH /produits/{id}/stock
	public record ModificationProduit(
			@NotBlank @Size(max = 150) String nom,
			@Size(max = 2000) String description,
			@NotNull @Positive @Digits(integer = 7, fraction = 3) BigDecimal prix,
			@NotNull Long categorieId,
			List<String> images,
			@NotNull Produit.Statut statut,
			@Size(max = 255) String adresseAtelier) {
	}

	public record ProduitReponse(Long id, String nom, String description, BigDecimal prix, List<String> images,
			Long categorieId, String categorieNom, String artisanId, Produit.Statut statut,
			int quantiteDisponible, Instant dateCreation, Instant dateModification,
			Integer seuilAlerte, // renseigne seulement pour l'artisan (mes-produits)
			String adresseAtelier) {
	}

	public enum Operation { AJUSTER, RESERVER }

	public record OperationStock(@NotNull Operation operation, int quantite) {
	}

	public record StockReponse(Long produitId, int quantiteDisponible) {
	}
}
