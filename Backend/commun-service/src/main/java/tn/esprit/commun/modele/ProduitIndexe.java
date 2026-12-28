package tn.esprit.commun.modele;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// Vue de lecture d'un produit du Catalogue (sans le stock). statut : ACTIF ou MASQUE
@Document(collection = "produits", language = "french")
public record ProduitIndexe(
		@Id Long produitId,
		@TextIndexed(weight = 3) String nom,
		@TextIndexed String description,
		@Indexed @Field(targetType = FieldType.DECIMAL128) BigDecimal prix,
		@Indexed Long categorieId,
		String categorieNom,
		@Indexed String artisanId,
		List<String> images,
		String statut,
		Double noteMoyenne,
		Integer nombreAvis,
		Instant dernierEvenementAt,
		Instant dernierAvisAt) {
}
