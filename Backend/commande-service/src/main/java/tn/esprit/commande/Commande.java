package tn.esprit.commande;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

// Version reduite (une seule ligne) pour la demonstration ; le modele complet est celui de la fiche Commandes.
@Entity
public class Commande {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String clientId;    // "sub" Keycloak
	private Long produitId;     // identifiant du Catalogue, pas de cle etrangere
	private int quantite;

	@Column(precision = 10, scale = 3)
	private BigDecimal prixUnitaire; // prix au jour de l'achat

	@Column(precision = 12, scale = 3)
	private BigDecimal total;

	private String statut = "EN_ATTENTE_PAIEMENT";
	private Instant date = Instant.now();

	protected Commande() {
	}

	public Commande(String clientId, Long produitId, int quantite, BigDecimal prixUnitaire) {
		this.clientId = clientId;
		this.produitId = produitId;
		this.quantite = quantite;
		this.prixUnitaire = prixUnitaire;
		this.total = prixUnitaire.multiply(BigDecimal.valueOf(quantite));
	}

	public Long getId() { return id; }
	public String getClientId() { return clientId; }
	public Long getProduitId() { return produitId; }
	public int getQuantite() { return quantite; }
	public BigDecimal getPrixUnitaire() { return prixUnitaire; }
	public BigDecimal getTotal() { return total; }
	public String getStatut() { return statut; }
	public Instant getDate() { return date; }
}
