package tn.esprit.catalogue.messaging;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

// Contrat des evenements du Catalogue (fiche, section 4). Toute modification se discute avec les consommateurs.
public final class Evenements {

	private Evenements() {
	}

	public interface EvenementCatalogue {
		String cle(); // cle de routage, non serialisee
	}

	// I-7 : ProduitCree et ProduitModifie ont le meme contenu, seule la cle change
	public record ProduitPublie(String eventId, Instant occurredAt, Long produitId, String nom, String description,
			BigDecimal prix, Long categorieId, String categorieNom, String artisanId, String statut, List<String> images,
			@JsonIgnore boolean nouveau) implements EvenementCatalogue {
		@Override
		public String cle() {
			return nouveau ? "produit.cree" : "produit.modifie";
		}
	}

	// I-7
	public record ProduitSupprime(String eventId, Instant occurredAt, Long produitId) implements EvenementCatalogue {
		@Override
		public String cle() {
			return "produit.supprime";
		}
	}

	// L'admin retire le produit d'un artisan : Notifications le previent. La cle n'est pas en « produit.* » :
	// Commun et Avis ne la recoivent pas, ils ont deja produit.supprime
	public record ProduitRetire(String eventId, Instant occurredAt, Long produitId, String artisanId, String nom)
			implements EvenementCatalogue {
		@Override
		public String cle() {
			return "retrait.produit";
		}
	}

	// I-9
	public record StockBas(String eventId, Instant occurredAt, Long produitId, String artisanId,
			int quantiteDisponible, int seuilAlerte) implements EvenementCatalogue {
		@Override
		public String cle() {
			return "stock.bas";
		}
	}

	// I-8 : publie par Commandes, consomme par le Catalogue
	public record CommandeAnnulee(String eventId, Long commandeId, List<Ligne> lignes) {
		public record Ligne(Long produitId, int quantite) {
		}
	}

	public static String nouvelId() {
		return UUID.randomUUID().toString();
	}
}
