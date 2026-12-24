package tn.esprit.catalogue.produit;

import jakarta.persistence.*;
import org.hibernate.annotations.Check;

@Entity
@Check(constraints = "quantite_disponible >= 0")
public class Stock {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true)
	private Long produitId;

	@Column(name = "quantite_disponible", nullable = false)
	private int quantiteDisponible;

	private int seuilAlerte;

	@Version
	private long version;

	protected Stock() {
	}

	public Stock(Long produitId, int quantiteDisponible, int seuilAlerte) {
		this.produitId = produitId;
		this.quantiteDisponible = quantiteDisponible;
		this.seuilAlerte = seuilAlerte;
	}

	public Long getProduitId() { return produitId; }
	public int getQuantiteDisponible() { return quantiteDisponible; }
	public int getSeuilAlerte() { return seuilAlerte; }
}
