package tn.esprit.commun.modele;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// Une commande, vue par les evenements de Commandes, Paiement et Livraison.
// Elle est "payee" quand payeeLe est renseigne.
@Document("ventes")
public record Vente(
		@Id Long commandeId,
		@Indexed String clientId,
		List<Ligne> lignes,
		Boolean annulee,
		@Indexed Instant payeeLe,
		@Field(targetType = FieldType.DECIMAL128) BigDecimal montantConfirme,
		Instant livreeLe) {

	public record Ligne(@Indexed Long produitId, int quantite,
			@Field(targetType = FieldType.DECIMAL128) BigDecimal prixUnitaire) {
	}
}
