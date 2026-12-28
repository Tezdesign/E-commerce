package tn.esprit.catalogue.produit;

import jakarta.persistence.*;
import tn.esprit.catalogue.categorie.Categorie;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Produit {

	public enum Statut { ACTIF, MASQUE }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 150)
	private String nom;

	@Column(length = 2000)
	private String description;

	// le dinar a 3 decimales
	@Column(nullable = false, precision = 10, scale = 3)
	private BigDecimal prix;

	@ElementCollection(fetch = FetchType.EAGER)
	private List<String> images = new ArrayList<>();

	@ManyToOne(optional = false)
	private Categorie categorie;

	// "sub" du jeton Keycloak : pas de cle etrangere, jamais lu dans le corps de la requete
	@Column(nullable = false)
	private String artisanId;

	// où le livreur va chercher le colis ; vide sur les produits créés avant ce champ
	@Column(length = 255)
	private String adresseAtelier;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Statut statut = Statut.ACTIF;

	private Instant dateCreation = Instant.now();
	private Instant dateModification = dateCreation;

	protected Produit() {
	}

	public Produit(String nom, String description, BigDecimal prix, List<String> images, Categorie categorie, String artisanId) {
		this.nom = nom;
		this.description = description;
		this.prix = prix;
		if (images != null) this.images.addAll(images);
		this.categorie = categorie;
		this.artisanId = artisanId;
	}

	public void modifier(String nom, String description, BigDecimal prix, List<String> images, Categorie categorie, Statut statut) {
		this.nom = nom;
		this.description = description;
		this.prix = prix;
		this.images.clear();
		if (images != null) this.images.addAll(images);
		this.categorie = categorie;
		this.statut = statut;
		dateModification = Instant.now();
	}

	// absente de la demande : on garde l'adresse connue (le formulaire actuel ne l'envoie pas)
	public void situer(String adresseAtelier) {
		if (adresseAtelier != null) this.adresseAtelier = adresseAtelier;
	}

	public void masquer() {
		statut = Statut.MASQUE;
		dateModification = Instant.now();
	}

	public Long getId() { return id; }
	public String getNom() { return nom; }
	public String getDescription() { return description; }
	public BigDecimal getPrix() { return prix; }
	public List<String> getImages() { return images; }
	public Categorie getCategorie() { return categorie; }
	public String getArtisanId() { return artisanId; }
	public String getAdresseAtelier() { return adresseAtelier; }

	public Statut getStatut() { return statut; }
	public Instant getDateCreation() { return dateCreation; }
	public Instant getDateModification() { return dateModification; }
}
